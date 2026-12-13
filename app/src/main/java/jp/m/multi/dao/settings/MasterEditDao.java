package jp.m.multi.dao.settings;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import jp.m.multi.dto.settings.MasterEditPage.Kind;
import jp.m.multi.dto.settings.MasterEditPage.Row;
import jp.m.multi.dto.settings.SchoolSettings.Option;

public final class MasterEditDao {
    // 各行の名称、追加属性、使用中の参照先を同じSQLで取得し、一覧と更新直前の判定を揃える。
    private static String select(Kind kind) {
        return switch (kind) {
            case DEPARTMENT -> """
                    SELECT department_id AS id, row_version, department_name AS title, NULL AS attr,
                        NULL AS detail, NULL AS locked, NULL AS fixed
                    FROM department
                    """;
            case CLASS -> """
                    SELECT class_id AS id, row_version, class_name AS title, NULL AS attr,
                        CONCAT(year_no,'年度') AS detail, NULL AS locked, NULL AS fixed
                    FROM annual_class
                    """;
            case COURSE -> """
                    SELECT c.course_id AS id, c.row_version, c.course_name AS title, c.department_id AS attr,
                        d.department_name AS detail, NULL AS locked,
                        IF(EXISTS(SELECT 1 FROM annual_curriculum a WHERE a.course_id=c.course_id),
                            '年度課程で使用中です。別の学科へ移す場合は新しいコースを登録してください。', NULL) AS fixed
                    FROM course c JOIN department d USING(department_id)
                    """;
            case SUBJECT -> """
                    SELECT s.subject_id AS id, s.row_version, s.subject_name AS title, s.subject_kind AS attr,
                        IF(s.subject_kind='HR','朝HR','通常科目') AS detail, NULL AS locked,
                        IF(EXISTS(SELECT 1 FROM annual_subject a WHERE a.subject_id=s.subject_id),
                            '年度科目として登録済みのため、科目区分は変更できません。', NULL) AS fixed
                    FROM subject s
                    """;
            case ROOM -> """
                    SELECT r.room_id AS id, r.row_version, r.room_name AS title, r.room_use AS attr,
                        IF(r.room_use='CLASS','授業','選考予約') AS detail,
                        IF(EXISTS(SELECT 1 FROM school_booking b WHERE b.room_id=r.room_id),
                            '選考の予約記録があるため、新しい教室を登録してください。', NULL) AS locked,
                        IF(EXISTS(SELECT 1 FROM seat_plan s WHERE s.room_id=r.room_id)
                            OR EXISTS(SELECT 1 FROM weekly_placement p WHERE p.room_id=r.room_id),
                            '座席表または週時間割で使用中のため、用途は変更できません。', NULL) AS fixed
                    FROM room r
                    """;
            case QUALIFICATION -> """
                    SELECT q.qualification_id AS id, q.row_version, q.qualification_name AS title,
                        NULL AS attr, NULL AS detail,
                        IF(EXISTS(SELECT 1 FROM qualification_attempt a WHERE a.qualification_id=q.qualification_id),
                            '受験記録があるため、改称後の資格名は新しく登録してください。', NULL) AS locked,
                        NULL AS fixed
                    FROM qualification q
                    """;
        };
    }

    private static Row row(ResultSet r) throws SQLException {
        return new Row(r.getLong("id"), r.getLong("row_version"), r.getString("title"),
                r.getString("attr"), r.getString("detail"), r.getString("locked"), r.getString("fixed"));
    }

    public List<Row> list(Connection c, Kind kind, String search, boolean newest) throws SQLException {
        String sql = "SELECT * FROM (" + select(kind) + ") items WHERE LOCATE(?, CONCAT_WS(' ', title, detail)) > 0"
                + (newest ? " ORDER BY id DESC" : " ORDER BY title, detail, id");
        return query(c, sql, MasterEditDao::row, search);
    }

    public List<Option> departments(Connection c) throws SQLException {
        return query(c, "SELECT department_id, department_name FROM department ORDER BY department_name, department_id",
                r -> new Option(r.getLong(1), r.getString(2)));
    }

    public Row lock(Connection c, Kind kind, long id, long version) throws SQLException {
        // 参照状況を読む前に親行をロックする。同時登録側の外部キー検査と直列化する。
        String table = kind == Kind.CLASS ? "annual_class" : kind.getKey();
        String sql = "SELECT row_version FROM " + table + " WHERE " + kind.getKey() + "_id=? FOR UPDATE";
        var versions = query(c, sql, r -> r.getLong(1), id);
        if (versions.isEmpty() || versions.getFirst() != version) throw stale();
        return query(c, "SELECT * FROM (" + select(kind) + ") items WHERE id=?", MasterEditDao::row, id)
                .stream().findFirst().orElseThrow(MasterEditDao::stale);
    }

    public void save(Connection c, Kind kind, Row row, String name, String value) throws SQLException {
        long id = row.id(), version = row.version();
        int count = switch (kind) {
            case DEPARTMENT -> update(c, """
                    UPDATE department SET department_name=?, row_version=row_version+1
                    WHERE department_id=? AND row_version=?
                    """, name, id, version);
            case CLASS -> update(c, """
                    UPDATE annual_class SET class_name=?, row_version=row_version+1
                    WHERE class_id=? AND row_version=?
                    """, name, id, version);
            case COURSE -> update(c, """
                    UPDATE course SET course_name=?, department_id=?, row_version=row_version+1
                    WHERE course_id=? AND row_version=?
                    """, name, Long.parseLong(value), id, version);
            case SUBJECT -> update(c, """
                    UPDATE subject SET subject_name=?, subject_kind=?, row_version=row_version+1
                    WHERE subject_id=? AND row_version=?
                    """, name, value, id, version);
            case ROOM -> update(c, """
                    UPDATE room SET room_name=?, room_use=?, row_version=row_version+1
                    WHERE room_id=? AND row_version=?
                    """, name, value, id, version);
            case QUALIFICATION -> update(c, """
                    UPDATE qualification SET qualification_name=?, row_version=row_version+1
                    WHERE qualification_id=? AND row_version=?
                    """, name, id, version);
        };
        if (count != 1) throw stale();
    }

    private static IllegalArgumentException stale() {
        return new IllegalArgumentException("他の操作で登録内容が変わりました。最新の情報でやり直してください。");
    }
}
