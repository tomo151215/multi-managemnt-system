package jp.m.multi.dao.attendance;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import jp.m.multi.dto.attendance.AttendancePage.*;

public final class NoticeDao {
    public List<Student> students(Connection c) throws SQLException {
        String sql = """
                SELECT student_id,student_number,CONCAT_WS(' ',family_name,given_name) AS name
                FROM student ORDER BY student_number
                """;
        List<Student> result = new ArrayList<>();
        try (var st = c.prepareStatement(sql); ResultSet r = st.executeQuery()) {
            while (r.next()) result.add(AttendanceDao.student(r));
        }
        return result;
    }

    public List<Period> periods(Connection c, LocalDate date) throws SQLException {
        String sql = """
                SELECT v.period_id,v.period_name FROM period_version v
                WHERE v.valid_from=(SELECT MAX(p.valid_from) FROM period_version p WHERE p.period_id=v.period_id
                    AND p.valid_from<=?) ORDER BY v.starts_at
                """;
        List<Period> result = new ArrayList<>();
        try (var st = c.prepareStatement(sql)) {
            st.setObject(1, date);
            try (var r = st.executeQuery()) {
                while (r.next()) result.add(new Period(r.getLong(1), r.getString(2)));
            }
        }
        return result;
    }

    public List<Notice> notices(Connection c, LocalDate date) throws SQLException {
        String sql = """
                SELECT s.student_id,s.student_number,CONCAT_WS(' ',s.family_name,s.given_name) AS name,
                       n.row_version,p.period_id,v.period_name,COALESCE(n.whole_day_code,p.notice_code) AS code
                FROM notice_day n JOIN student s ON s.student_id=n.student_id
                LEFT JOIN notice_period p ON p.student_id=n.student_id AND p.day_date=n.day_date
                LEFT JOIN period_version v ON v.period_id=p.period_id AND v.valid_from=(
                    SELECT MAX(v0.valid_from) FROM period_version v0 WHERE v0.period_id=p.period_id
                        AND v0.valid_from<=n.day_date)
                WHERE n.day_date=? ORDER BY s.student_number,v.starts_at
                """;
        List<Notice> result = new ArrayList<>();
        try (var st = c.prepareStatement(sql)) {
            st.setObject(1, date);
            try (var r = st.executeQuery()) {
                while (r.next()) result.add(new Notice(AttendanceDao.student(r), r.getLong("row_version"),
                        r.getObject("period_id", Long.class), r.getString("period_name"), r.getString("code")));
            }
        }
        return result;
    }

    // 連絡がまだない場合も、親となる生徒行で初回作成を直列化する。
    public void replace(Connection c, NoticeChange change) throws SQLException {
        try (var st = c.prepareStatement("""
                SELECT x.exit_on FROM student s LEFT JOIN student_exit x USING(student_id)
                WHERE s.student_id=? FOR UPDATE
                """)) {
            st.setLong(1, change.student());
            try (var r = st.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("対象の生徒が見つかりません。");
                LocalDate exit = r.getObject(1, LocalDate.class);
                if (!change.delete() && exit != null && !change.date().isBefore(exit)) {
                    throw new IllegalArgumentException("卒業・退学日以降の事前連絡は登録できません。");
                }
            }
        }
        long current = -1;
        try (var st = c.prepareStatement("SELECT row_version FROM notice_day WHERE student_id=? AND day_date=? FOR UPDATE")) {
            st.setLong(1, change.student());
            st.setObject(2, change.date());
            try (var r = st.executeQuery()) {
                if (r.next()) current = r.getLong(1);
            }
        }
        if (current != change.version() || (current < 0 && change.delete())) {
            throw new ConcurrentModificationException("事前連絡が変更されました。現在の内容を確認してください。");
        }
        if (current >= 0) {
            // fk_notice_period_1 は NO ACTION。終日へ変更する場合も子行を先に除く。
            try (var st = c.prepareStatement("DELETE FROM notice_period WHERE student_id=? AND day_date=?")) {
                st.setLong(1, change.student());
                st.setObject(2, change.date());
                st.executeUpdate();
            }
            try (var st = c.prepareStatement("DELETE FROM notice_day WHERE student_id=? AND day_date=?")) {
                st.setLong(1, change.student());
                st.setObject(2, change.date());
                st.executeUpdate();
            }
        }
        if (change.delete()) return;
        String sql = """
                INSERT INTO notice_day(student_id,day_date,scope_code,whole_day_code,row_version)
                VALUES (?,?,?,?,?)
                """;
        try (var st = c.prepareStatement(sql)) {
            st.setLong(1, change.student());
            st.setObject(2, change.date());
            st.setString(3, change.whole().isEmpty() ? "PERIOD" : "ALL");
            st.setString(4, change.whole().isEmpty() ? null : change.whole());
            // 削除後に同じ生徒・日付で再作成されても、旧画面の版番号で上書きさせない。
            st.setLong(5, current < 0 ? ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE / 2) : current + 1);
            st.executeUpdate();
        }
        try (var st = c.prepareStatement(
                "INSERT INTO notice_period(student_id,day_date,period_id,notice_code) VALUES (?,?,?,?)")) {
            for (var entry : change.codes().entrySet()) {
                st.setLong(1, change.student());
                st.setObject(2, change.date());
                st.setLong(3, entry.getKey());
                st.setString(4, entry.getValue());
                st.addBatch();
            }
            if (!change.codes().isEmpty()) st.executeBatch();
        }
    }
}
