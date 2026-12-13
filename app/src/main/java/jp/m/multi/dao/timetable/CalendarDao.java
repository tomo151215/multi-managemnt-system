package jp.m.multi.dao.timetable;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import jp.m.multi.dto.timetable.CalendarPlan;
import jp.m.multi.dto.timetable.CalendarPlan.*;

public final class CalendarDao {
    private final DayChangeDao changes = new DayChangeDao();
    // 年度、学校日、実施枠、予約の順でロックする。期間内の未登録日も年度行を起点に直列化する。
    public CalendarPlan inspect(Connection c, Change change, boolean lock) throws SQLException {
        var first = change.first();
        var last = change.last();
        int from = first.minusMonths(3).getYear();
        int to = last.minusMonths(3).getYear();
        String guard = lock ? " FOR UPDATE" : "";
        var years = query(c,"SELECT year_no FROM school_year WHERE year_no BETWEEN ? AND ? ORDER BY year_no" + guard,
                r -> r.getInt(1), from, to);
        if (years.size()!=to-from+1) throw new IllegalArgumentException("対象期間の学校年度を先に登録してください。");
        var days = new HashMap<LocalDate,DayState>();
        try (var st = c.prepareStatement("""
                SELECT day_date,day_kind,row_version FROM school_day WHERE day_date BETWEEN ? AND ? ORDER BY day_date
                """ + guard)) {
            st.setObject(1, first);
            st.setObject(2, last);
            try (var r = st.executeQuery()) {
                while (r.next()) days.put(r.getObject(1,LocalDate.class),new DayState(r.getString(2),r.getLong(3)));
            }
        }
        if (change.kind().isEmpty() && days.size()!=change.dayCount())
            throw new IllegalArgumentException("未登録の学校日があります。開校状態を指定してください。");
        if (!change.closes()) return new CalendarPlan(change,days,List.of(),List.of());

        var lessons = query(c,"""
                SELECT l.lesson_id,l.row_version,l.confirmed_at IS NOT NULL OR
                       EXISTS(SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id) AS has_records
                FROM lesson l JOIN school_day d ON d.day_date=l.day_date AND d.day_kind='OPEN'
                WHERE l.day_date BETWEEN ? AND ? ORDER BY l.lesson_id
                """ + guard, r -> {
                    if (r.getBoolean(3))
                        throw new IllegalArgumentException("確定済みまたは出欠記録のある授業を含むため、開校状態を変更できません。");
                    return new Affected(r.getLong(1), r.getLong(2));
                }, first, last);
        var bookings = query(c,"""
                SELECT b.selection_id,s.row_version FROM school_booking b
                JOIN selection_step s ON s.selection_id=b.selection_id
                JOIN school_day d ON d.day_date=b.day_date AND d.day_kind='OPEN'
                WHERE b.day_date BETWEEN ? AND ? AND TIMESTAMP(b.day_date,b.starts_at)>NOW(6)
                ORDER BY b.selection_id
                """ + guard, r -> new Affected(r.getLong(1),r.getLong(2)), first, last);
        return new CalendarPlan(change,days,lessons,bookings);
    }

    public void apply(Connection c, CalendarPlan expected) throws SQLException {
        var change = expected.change();
        if (!inspect(c,change,true).equals(expected)) {
            throw new IllegalArgumentException("学校日程、授業または予約が変わりました。対象期間を再確認してください。");
        }
        for (LocalDate date=change.first(); !date.isAfter(change.last()); date=date.plusDays(1)) {
            DayState old = expected.days().get(date);
            if (old==null) {
                update(c,"INSERT INTO school_day(day_date,year_no,day_kind) VALUES (?,?,?)",
                        date,date.minusMonths(3).getYear(),change.kind());
            } else if (!change.kind().isEmpty() && !change.kind().equals(old.kind())) {
                // tr_school_day_bu が未実績授業と未開始予約を同じトランザクションで整理する。
                int affected = update(c,"""
                        UPDATE school_day SET day_kind=?,row_version=row_version+1 WHERE day_date=? AND row_version=?
                        """,change.kind(),date,old.version());
                if (affected!=1) throw new IllegalArgumentException("学校日程が更新されています。再確認してください。");
            }
            if (change.kind().equals("OPEN") && (old==null || !old.kind().equals("OPEN"))) {
                changes.fillMissing(c,date);
            }
            if (!change.name().isEmpty()) {
                update(c,"INSERT INTO calendar_item(day_date,item_kind,item_name) VALUES (?,?,?)",
                        date,change.itemKind(),change.name());
            }
        }
        if (change.closes()) {
            boolean remaining = query(c,"""
                    SELECT EXISTS(SELECT 1 FROM lesson WHERE day_date BETWEEN ? AND ?)
                        OR EXISTS(SELECT 1 FROM school_booking WHERE day_date BETWEEN ? AND ?
                                  AND TIMESTAMP(day_date,starts_at)>NOW(6))
                    """,r -> r.getBoolean(1),change.first(),change.last(),change.first(),change.last()).getFirst();
            if (remaining) throw new IllegalArgumentException("授業・予約の整理が完了しなかったため、変更を取り消しました。");
        }
    }

    public void editItem(Connection c, long item, long version, Change change) throws SQLException {
        int count = update(c,"""
                UPDATE calendar_item SET item_kind=?,item_name=?,row_version=row_version+1
                WHERE item_id=? AND day_date=? AND row_version=?
                """, change.itemKind(),change.name(),item,change.first(),version);
        if (count!=1) throw new IllegalArgumentException("予定が更新されています。内容を再確認してください。");
    }
}
