package jp.m.multi.dao.career;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import jp.m.multi.dto.career.Career.*;
import static jp.m.multi.dao.Jdbc.query;

public final class BookingDao {
    private record Hours(String display, int firstMinute, int lastMinute) { }
    // 開始済みでも予定中なら再予約可。実施済みの選考と終了案件は既存予約の取消だけを許す。
    private static final String ENDED = """
            (d.state_code<>'PLANNED' OR EXISTS(
                SELECT 1 FROM application_progress p WHERE p.application_id=a.application_id
                  AND p.progress_code IN ('REJECTED','WITHDRAWN','CANCELLED')))
            """;

    public List<Slot> venues(Connection c) throws SQLException {
        return query(c,"SELECT room_id,room_name FROM room WHERE room_use='SELECTION' ORDER BY room_name,room_id",
                r->new Slot(r.getLong(1),r.getString(2),null,null,null,null));
    }

    public Week week(Connection c,long owner,LocalDate date,long room,LocalDateTime now) throws SQLException {
        LocalDate monday=date.minusDays(date.getDayOfWeek().getValue()-1);
        var rooms=venues(c);
        if(rooms.isEmpty()) return new Week(monday,List.of(),rooms,0);
        Slot selected=room==0?rooms.getFirst():rooms.stream().filter(s->s.room()==room).findFirst()
                .orElseThrow(()->new IllegalArgumentException("選考用の部屋を選び直してください。"));
        var hours=jp.m.multi.dao.Jdbc.query(c,"""
                SELECT d.day_date,CONCAT(LEFT(s.opens_at,5),' 〜 ',LEFT(s.closes_at,5)),
                    CEIL(TIME_TO_SEC(s.opens_at)/60),LEAST(1439,FLOOR(TIME_TO_SEC(s.closes_at)/60))
                FROM school_calendar d JOIN school_setting s ON s.setting_id=1
                WHERE d.day_kind='OPEN' AND d.day_date BETWEEN ? AND ?
                """,r->java.util.Map.entry(r.getObject(1,LocalDate.class),new Hours(r.getString(2),r.getInt(3),r.getInt(4))),
                monday,monday.plusDays(4)).stream().collect(java.util.stream.Collectors.toMap(java.util.Map.Entry::getKey,java.util.Map.Entry::getValue));
        var booked=query(c,"""
                SELECT b.day_date,TIME_FORMAT(b.starts_at,'%H:%i'),TIME_FORMAT(b.ends_at,'%H:%i'),
                    IF(?=0 OR a.student_id=?,CONCAT(s.family_name,' ',s.given_name),NULL),
                    IF(?=0,op.school_email,NULL)
                FROM school_booking b JOIN selection_step d USING(selection_id) JOIN job_application a USING(application_id)
                JOIN student s USING(student_id) JOIN account op ON op.account_id=b.booked_by
                WHERE b.room_id=? AND b.day_date BETWEEN ? AND ? ORDER BY b.day_date,b.starts_at
                """,r->java.util.Map.entry(r.getObject(1,LocalDate.class),new Slot(selected.room(),selected.roomName(),
                        r.getString(2),r.getString(3),r.getString(4),r.getString(5))),owner,owner,owner,selected.room(),monday,monday.plusDays(4));
        var days=new ArrayList<BookingDay>();
        for(int i=0;i<5;i++) {
            var d=monday.plusDays(i);
            var h=hours.get(d);
            var slots=booked.stream().filter(e->e.getKey().equals(d)).map(java.util.Map.Entry::getValue).toList();
            int earliest=d.equals(now.toLocalDate())?now.toLocalTime().toSecondOfDay()/60+1:0;
            var free=h==null || d.isBefore(now.toLocalDate()) ? List.<Slot>of() :
                    freeSlots(slots.isEmpty()?List.of(selected):slots,Math.max(earliest,h.firstMinute()),h.lastMinute());
            days.add(new BookingDay(d,h==null?null:h.display(),slots,free));
        }
        return new Week(monday,days,rooms,selected.room());
    }

    /** 対象生徒の選考だけを除外する。空き枠に他人の名前や選考IDは含めない。 */
    public List<AvailableRoom> available(Connection c, long owner, long step,
            LocalDateTime from, LocalDateTime to, LocalDateTime now) throws SQLException {
        if (step!=0 && query(c,"""
                SELECT 1 FROM selection_step s JOIN job_application a USING(application_id)
                WHERE s.selection_id=? AND a.student_id=? AND s.state_code='PLANNED'
                """, r->true,step,owner).isEmpty()) throw new SecurityException();
        var day=from.toLocalDate();
        var hours=query(c,"""
                SELECT CEIL(TIME_TO_SEC(s.opens_at)/60),LEAST(1439,FLOOR(TIME_TO_SEC(s.closes_at)/60))
                FROM school_setting s JOIN school_calendar d ON d.day_date=? AND d.day_kind='OPEN'
                WHERE s.setting_id=1 AND NOT EXISTS (
                    SELECT 1 FROM student_membership m JOIN school_term t USING(term_id)
                    WHERE m.student_id=? AND m.status_code='LEAVE' AND d.day_date BETWEEN t.starts_on AND t.ends_on)
                """, r->new Hours("",r.getInt(1),r.getInt(2)),day,owner);
        if (hours.isEmpty()) return List.of();
        var slots=query(c,"""
                SELECT r.room_id,r.room_name,LEFT(b.starts_at,5),LEFT(b.ends_at,5)
                FROM room r LEFT JOIN school_booking b ON b.room_id=r.room_id AND b.day_date=? AND b.selection_id<>?
                WHERE r.room_use='SELECTION' ORDER BY r.room_name,r.room_id,b.starts_at
                """,r->new Slot(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),null,null),day,step);
        int earliest=day.equals(now.toLocalDate()) ? now.toLocalTime().toSecondOfDay()/60+1 : 0;
        return freeSlots(slots,Math.max(hours.getFirst().firstMinute(),earliest),hours.getFirst().lastMinute())
                .stream().filter(s -> !from.toLocalTime().isBefore(LocalTime.parse(s.start()))
                        && !to.toLocalTime().isAfter(LocalTime.parse(s.end())))
                .map(s -> new AvailableRoom(s.room(),s.roomName(),s.start(),s.end())).toList();
    }

    // 生徒には他人の選考ID、氏名、操作者、企業を返さない。
    public Rooms rooms(Connection c, long owner, LocalDate date, String search) throws SQLException {
        var hours = query(c, """
                SELECT CONCAT(s.opens_at,' ～ ',s.closes_at),
                       CEIL(TIME_TO_SEC(s.opens_at)/60),LEAST(1439,FLOOR(TIME_TO_SEC(s.closes_at)/60))
                FROM school_calendar d JOIN school_setting s ON s.setting_id=1
                WHERE d.day_date=? AND d.day_kind='OPEN' AND WEEKDAY(d.day_date)<5
                """, r -> new Hours(r.getString(1),r.getInt(2),r.getInt(3)),date).stream().findFirst().orElse(null);
        var slots = query(c, """
                SELECT r.room_id,r.room_name,TIME_FORMAT(b.starts_at,'%H:%i'),TIME_FORMAT(b.ends_at,'%H:%i'),
                    CASE WHEN ?=0 OR s.student_id=? THEN CONCAT(s.family_name,' ',s.given_name) END,
                    CASE WHEN ?=0 THEN operator.school_email END
                FROM room r LEFT JOIN school_booking b ON r.room_id=b.room_id AND b.day_date=?
                LEFT JOIN selection_step d ON b.selection_id=d.selection_id
                LEFT JOIN job_application a ON d.application_id=a.application_id
                LEFT JOIN student s ON a.student_id=s.student_id LEFT JOIN account operator ON b.booked_by=operator.account_id
                WHERE r.room_use='SELECTION' ORDER BY r.room_name,r.room_id,b.starts_at
                """, r -> new Slot(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),
                        r.getString(5),r.getString(6)),owner,owner,owner,date);
        var choices = query(c, """
                SELECT d.selection_id,d.row_version,c.company_name,CONCAT(s.student_number,' ',s.family_name,' ',s.given_name),
                       d.selection_kind,d.other_name,d.starts_at,d.ends_at,r.room_name,b.day_date,
                       TIME_FORMAT(b.starts_at,'%H:%i'),TIME_FORMAT(b.ends_at,'%H:%i'),
                       /*eligibility*/ AS ended
                FROM selection_step d JOIN job_application a USING(application_id) JOIN student s USING(student_id)
                JOIN company c USING(company_id) LEFT JOIN school_booking b USING(selection_id) LEFT JOIN room r USING(room_id)
                WHERE (?=0 OR a.student_id=?) AND (d.state_code='PLANNED' OR b.selection_id IS NOT NULL)
                  AND LOCATE(?,CONCAT(s.student_number,s.family_name,s.given_name,c.company_name))>0
                HAVING ended=0 OR b.day_date IS NOT NULL
                ORDER BY b.day_date=? DESC,b.day_date DESC,d.starts_at,c.company_name,d.sort_no
                """.replace("/*eligibility*/",ENDED),r -> new Reservation(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),
                        r.getObject(7,LocalDateTime.class),r.getObject(8,LocalDateTime.class),r.getString(9),
                        r.getString(10),r.getString(11),r.getString(12),r.getBoolean(13)),owner,owner,search,date);
        return new Rooms(date,hours==null ? null : hours.display(),slots,
                hours==null ? List.of() : freeSlots(slots,hours.firstMinute(),hours.lastMinute()),choices);
    }

    // 同室の予約の両端から5分離す。ここは表示用で、確定時にはDBで再検査する。
    static List<Slot> freeSlots(List<Slot> slots, int opens, int closes) {
        List<Slot> free = new ArrayList<>();
        Slot previous = null;
        int start = opens;
        for (Slot slot : slots) {
            if (previous != null && previous.room()!=slot.room()) {
                addFree(free,previous,start,closes);
                start = opens;
            }
            if (slot.start()!=null) {
                addFree(free,slot,start,Math.min(closes,LocalTime.parse(slot.start()).toSecondOfDay()/60-5));
                start = Math.max(start,LocalTime.parse(slot.end()).toSecondOfDay()/60+5);
            }
            previous = slot;
        }
        if (previous!=null) addFree(free,previous,start,closes);
        return List.copyOf(free);
    }

    private static void addFree(List<Slot> free,Slot slot,int start,int end) {
        if (start<end) free.add(new Slot(slot.room(),slot.roomName(),time(start),time(end),null,null));
    }

    private static String time(int minutes) {
        return String.format(Locale.ROOT,"%02d:%02d",minutes/60,minutes%60);
    }

    public void replace(Connection c, long owner, long actor, long selection, long version, Long room,
                        LocalDate day, LocalTime start, LocalTime end, LocalDateTime from, LocalDateTime until)
            throws SQLException {
        record Target(long version,boolean ended) { }
        var target = query(c, """
                SELECT d.row_version,%s FROM selection_step d JOIN job_application a USING(application_id)
                LEFT JOIN school_booking b USING(selection_id)
                WHERE d.selection_id=? AND (?=0 OR a.student_id=?)
                  AND (? IS NOT NULL OR b.selection_id IS NOT NULL)
                """.formatted(ENDED),r -> new Target(r.getLong(1),r.getBoolean(2)),selection,owner,owner,day);
        if (target.isEmpty()) throw new SecurityException();
        if (version!=target.getFirst().version()) throw new IllegalArgumentException("選考の情報が更新されました。日程をご確認ください。");
        if (day!=null && target.getFirst().ended())
            throw new IllegalArgumentException("実施済みの選考と終了した案件では、予約の取消のみ可能です。");
        // DB手続き内で操作者と選考の版をロック下で再検査し、旧予約を削除してから新しい予約を作る。
        try (var call = c.prepareStatement("CALL replace_school_booking(?,?,?,?,?,?,?,?,?)")) {
            Object[] args={selection,version,actor,room,day,start,end,from,until};
            for (int i=0;i<args.length;i++) call.setObject(i+1,args[i]);
            call.execute();
        }
    }
}
