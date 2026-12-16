package jp.m.multi.service.career;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import javax.sql.DataSource;
import jp.m.multi.dao.career.BookingDao;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.career.Career.Rooms;

public final class BookingService {
    private final DataSource source;
    private final Clock clock;
    private final BookingDao dao = new BookingDao();

    public BookingService(DataSource source, Clock clock) { this.source=source; this.clock=clock; }

    public jp.m.multi.dto.career.Career.Week week(LoginUserDto actor, LocalDate date, long room) throws SQLException {
        long owner=CareerService.owner(actor);
        checkDate(date);
        try(var c=source.getConnection()) { return dao.week(c,owner,date,room,LocalDateTime.now(clock)); }
    }

    public java.util.List<jp.m.multi.dto.career.Career.AvailableRoom> available(LoginUserDto actor, long step,
            LocalDateTime start, LocalDateTime end) throws SQLException {
        long owner = CareerService.owner(actor);
        if (owner == 0) throw new SecurityException();
        var now = LocalDateTime.now(clock);
        if (step < 0 || start == null || end == null || !start.isAfter(now) || !end.isAfter(start)
                || !start.toLocalDate().equals(end.toLocalDate()) || start.getDayOfWeek().getValue()>5
                || start.getSecond()!=0 || start.getNano()!=0 || end.getSecond()!=0 || end.getNano()!=0)
            throw new IllegalArgumentException("同じ平日の未来の時間帯を1分単位で指定してください。");
        checkDate(start.toLocalDate());
        try (var c=source.getConnection()) { return dao.available(c,owner,step,start,end,now); }
    }

    public Rooms load(LoginUserDto actor, LocalDate date, String search) throws SQLException {
        long owner = CareerService.owner(actor);
        if (date == null) {
            date = LocalDate.now(clock);
            if (date.getDayOfWeek().getValue() > 5) {
                date = date.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
            }
        }
        checkDate(date);
        try (var c = source.getConnection()) {
            c.setReadOnly(true);
            c.setTransactionIsolation(java.sql.Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                var result = dao.rooms(c,owner,date,search==null ? "" : search);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private static void checkDate(LocalDate date) {
        if (date.isBefore(LocalDate.of(1000,4,1)) || date.isAfter(LocalDate.of(9999,3,31)))
            throw new IllegalArgumentException("学校年度の範囲内で日付を選択してください。");
    }

    public void replace(LoginUserDto actor,long selection,long version,Long room,LocalDate day,
                        LocalTime start,LocalTime end,LocalDateTime from,LocalDateTime until) throws SQLException {
        long owner = CareerService.owner(actor);
        if (selection<1 || version<0) throw new IllegalArgumentException("対象の選考を確認してください。");
        if (day!=null) {
            checkDate(day);
            if (room==null || room<1 || day.getDayOfWeek().getValue()>5 || start==null || end==null ||
                    start.getSecond()!=0 || end.getSecond()!=0 || start.getNano()!=0 || end.getNano()!=0 ||
                    !start.isBefore(end) || !day.atTime(start).isAfter(LocalDateTime.now(clock)))
                throw new IllegalArgumentException("平日の未来の時間帯を1分単位で選択してください。");
            var begin = from==null ? day.atTime(start) : from;
            var finish = until==null ? day.atTime(end) : until;
            if (begin.isBefore(day.atTime(start)) || finish.isAfter(day.atTime(end)) || !begin.isBefore(finish)
                    || begin.getNano()%1000!=0 || finish.getNano()%1000!=0)
                throw new IllegalArgumentException("選考の開始から終了までを含む予約時間を選んでください。");
        } else if (room!=null || start!=null || end!=null || from!=null || until!=null) {
            throw new IllegalArgumentException("予約日を指定してください。");
        }
        try (var c = source.getConnection()) {
            dao.replace(c,owner,actor.getAccountId(),selection,version,room,day,start,end,from,until);
        } catch (SQLException e) {
            if (e.getErrorCode()==1205 || e.getErrorCode()==1213)
                throw new IllegalArgumentException("同時に予約の変更がありました。最新の空き状況を確認してください。");
            if ("45000".equals(e.getSQLState()) || "23000".equals(e.getSQLState()) || "40001".equals(e.getSQLState()))
                throw new IllegalArgumentException("変更できませんでした。選考の更新、開校時間、休学期間と前後5分の空きを確認してください。");
            throw e;
        }
    }
}
