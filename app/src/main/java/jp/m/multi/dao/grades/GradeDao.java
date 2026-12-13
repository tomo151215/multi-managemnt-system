package jp.m.multi.dao.grades;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dao.academic.JdbcStudentGradeDao;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.grades.GradeEdit;
import jp.m.multi.dto.grades.GradePage;
import jp.m.multi.dto.grades.GradeSearch;

public final class GradeDao {
    public List<GradePage.Row> search(Connection c, long staff, GradeSearch f) throws SQLException {
        String sort = switch (f.sort()) {
            case "high" -> "g.twice_score DESC,";
            case "low" -> "g.twice_score IS NULL,g.twice_score,";
            case "kana" -> "s.family_name_kana,s.given_name_kana,";
            case "subject" -> "g.subject_name,";
            case "band" -> "annual.band IS NULL,annual.band,";
            case "term" -> "g.period,";
            default -> "";
        };
        // 要件 8.2。絞り込んだ生徒だけで順位を再計算しない。年間評価は年間行からのみ取得。
        String sql = JdbcStudentGradeDao.STAFF_DIRECTORY + """
                SELECT g.*,s.student_number,CONCAT_WS(' ',s.family_name,s.given_name) AS name,
                       m.enrolled,tg.row_version,tg.published_at,annual.band AS annual_band
                FROM evaluated g JOIN student s ON s.student_id=g.student_id
                JOIN evaluated annual ON annual.student_id=g.student_id AND annual.subject_id=g.subject_id
                     AND annual.period=3
                LEFT JOIN slots m ON m.student_id=g.student_id AND m.subject_id=g.subject_id AND m.term_no=g.period
                LEFT JOIN term_grade tg ON tg.student_id=g.student_id AND tg.offering_id=m.enrolled
                WHERE (?=0 OR g.period=?) AND (?='index' OR g.period<3)
                    AND (?='all' OR g.state=?) AND (?='all' OR annual.band=?)
                    AND LOCATE(?,CONCAT_WS(' ',s.student_number,CONCAT(s.family_name,s.given_name),
                        CONCAT(s.family_name_kana,s.given_name_kana)))>0
                    AND LOCATE(?,g.subject_name)>0
                    AND (?='all' OR EXISTS (
                        SELECT 1 FROM slots mine JOIN weekly_placement p ON p.offering_id=mine.enrolled
                        WHERE mine.student_id=g.student_id AND mine.subject_id=g.subject_id
                          AND (g.period=3 OR mine.term_no=g.period) AND p.staff_id=?))
                """ + (f.min() == null ? "" : " AND g.twice_score>=? ")
                    + (f.max() == null ? "" : " AND g.twice_score<=? ")
                    + " ORDER BY " + sort + "s.student_number,g.subject_name,g.subject_id,g.period LIMIT ? OFFSET ?";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, f.year());
            st.setInt(2, f.term());
            st.setInt(3, f.term());
            st.setString(4, f.tab());
            st.setString(5, f.state());
            st.setString(6, f.state());
            st.setString(7, f.band());
            st.setString(8, f.band());
            st.setString(9, f.student().replace(" ", "").replace("　", ""));
            st.setString(10, f.subject());
            st.setString(11, f.scope());
            st.setLong(12, staff);
            int i = 13;
            if (f.min() != null) st.setBigDecimal(i++, f.min().add(f.min()));
            if (f.max() != null) st.setBigDecimal(i++, f.max().add(f.max()));
            st.setInt(i++, GradeSearch.PAGE_SIZE + 1);
            st.setInt(i, (f.page() - 1) * GradeSearch.PAGE_SIZE);
            try (ResultSet rs = st.executeQuery()) {
                List<GradePage.Row> rows = new ArrayList<>();
                while (rs.next()) {
                    GradeDto grade = new GradeDto(rs.getInt("period"), rs.getLong("subject_id"), rs.getString("subject_name"),
                            rs.getString("requirement"), rs.getString("state"), rs.getBigDecimal("score"),
                            rs.getString("band"), rs.getObject("standing", Integer.class), rs.getInt("population"),
                            rs.getBigDecimal("mean_score"), rs.getBigDecimal("deviation"));
                    rows.add(new GradePage.Row(rs.getLong("student_id"), rs.getString("student_number"),
                            rs.getString("name"), rs.getObject("enrolled", Long.class),
                            rs.getObject("row_version", Long.class), rs.getObject("published_at", LocalDateTime.class),
                            grade, rs.getString("annual_band")));
                }
                return rows;
            }
        }
    }

    public boolean lockEnrollment(Connection c, GradeEdit edit) throws SQLException {
        String sql = """
                SELECT e.offering_id FROM enrollment e
                JOIN subject_offering o ON o.offering_id=e.offering_id AND o.term_curriculum_id=e.term_curriculum_id
                JOIN school_term t ON t.term_id=e.term_id
                JOIN student_membership m ON m.student_id=e.student_id AND m.term_id=e.term_id
                    AND m.term_curriculum_id=e.term_curriculum_id
                WHERE e.offering_id=? AND e.student_id=? AND t.year_no=? AND t.term_no=?
                    AND o.subject_kind='SUBJECT' AND m.status_code='ENROLLED' FOR UPDATE
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, edit.offering());
            st.setLong(2, edit.student());
            st.setInt(3, edit.year());
            st.setInt(4, edit.term());
            try (ResultSet rs = st.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean save(Connection c, GradeEdit edit, LocalDateTime now) throws SQLException {
        String sql = edit.version() == null
                ? "INSERT INTO term_grade(score,published_at,offering_id,student_id) VALUES (?,?,?,?)"
                : """
                  UPDATE term_grade SET score=?,published_at=IF(?,COALESCE(published_at,?),NULL),
                        row_version=row_version+1 WHERE offering_id=? AND student_id=? AND row_version=?
                  """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            int i = 1;
            st.setBigDecimal(i++, edit.score());
            if (edit.version() != null) st.setBoolean(i++, edit.publish());
            st.setObject(i++, edit.publish() ? now : null);
            st.setLong(i++, edit.offering());
            st.setLong(i++, edit.student());
            if (edit.version() != null) st.setLong(i, edit.version());
            return st.executeUpdate() == 1;
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) return false; // 初回保存の競合。既存行を上書きしない。
            throw e;
        }
    }
}
