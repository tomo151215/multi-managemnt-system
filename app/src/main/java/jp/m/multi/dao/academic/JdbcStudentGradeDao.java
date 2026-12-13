package jp.m.multi.dao.academic;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.academic.GradeDto;

public final class JdbcStudentGradeDao implements StudentGradeDao {
    @Override
    public GradeDto.Summary summary(Connection c, long student, int year) throws SQLException {
        String sql = """
                SELECT COUNT(DISTINCT o.subject_id),COUNT(g.score),ROUND(AVG(g.score),2)
                FROM enrollment e JOIN subject_offering o USING(offering_id)
                JOIN school_term t ON t.term_id=e.term_id
                LEFT JOIN term_grade g ON g.offering_id=e.offering_id AND g.student_id=e.student_id
                    AND g.published_at IS NOT NULL
                WHERE e.student_id=? AND t.year_no=? AND o.subject_kind='SUBJECT'
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, student);
            st.setInt(2, year);
            try (ResultSet r = st.executeQuery()) {
                r.next();
                return new GradeDto.Summary(r.getInt(1), r.getInt(2), r.getBigDecimal(3));
            }
        }
    }

    // 集団を先に計算し、最後に本人の行だけを取り出す。学科・コースは母集団を分割しない。
    // 年間は得点の2倍値で比較する。片学期履修と通年履修を順位・評価の丸め誤差なく比較できる。
    private static final String GRADES = """
            , scores AS (
                SELECT student_id,subject_id,term_no AS period,subject_name,requirement,state,
                       visible_score * 2 AS twice_score FROM slots WHERE enrolled IS NOT NULL
                UNION ALL
                SELECT student_id,subject_id,3,COALESCE(MAX(CASE WHEN term_no=2 AND enrolled IS NOT NULL THEN subject_name END),
                                                         MAX(CASE WHEN enrolled IS NOT NULL THEN subject_name END)),NULL,
                       CASE WHEN MIN(ready)=0 THEN 'INCOMPLETE'
                            WHEN COUNT(visible_score)<COUNT(enrolled) THEN 'UNAVAILABLE'
                            WHEN MAX(state='PRIVATE')=1 THEN 'PRIVATE' ELSE 'PUBLIC' END,
                       CASE WHEN MIN(ready)=1 AND COUNT(visible_score)=COUNT(enrolled)
                            THEN IF(COUNT(enrolled)=1,2*SUM(visible_score),SUM(visible_score)) END
                FROM slots GROUP BY student_id,subject_id
            ), centered AS (
                SELECT scores.*,twice_score - MIN(twice_score) OVER (PARTITION BY period,subject_id) AS delta
                FROM scores
            ), ranked AS (
                SELECT centered.*, RANK() OVER (cohort ORDER BY twice_score DESC) AS standing,
                       COUNT(twice_score) OVER cohort AS population,AVG(twice_score) OVER cohort AS mu,
                       AVG(delta * 1e0) OVER cohort AS mean_delta,STDDEV_POP(delta) OVER cohort AS sigma
                FROM centered WINDOW cohort AS (PARTITION BY period,subject_id)
            ), evaluated AS (
            SELECT student_id,subject_id,period,subject_name,requirement,state,twice_score,twice_score/2 AS score,
                   CASE WHEN period=3 AND twice_score IS NOT NULL THEN
                       CASE WHEN twice_score>=160 THEN 'A' WHEN twice_score>=140 THEN 'B'
                            WHEN twice_score>=120 THEN 'C' ELSE 'D' END END AS band,
                   IF(twice_score IS NULL,NULL,standing) AS standing,population,
                   IF(twice_score IS NULL,NULL,ROUND(mu/2,2)) AS mean_score,
                   ROUND(50+10*(delta-mean_delta)/NULLIF(sigma,0),2) AS deviation
            FROM ranked
            )
            """;

    /** 教職員の一覧も、個票と同じ母集団・計算式で集計してから検索する。 */
    public static final String STAFF_DIRECTORY = StudentCourseSql.FOR_ALL_STAFF + GRADES;

    @Override
    public List<GradeDto> grades(Connection c, long student, int year) throws SQLException {
        return readGrades(c, student, year, StudentCourseSql.FOR_COHORT);
    }

    @Override
    public List<GradeDto> gradesForStaff(Connection c, long student, int year) throws SQLException {
        return readGrades(c, student, year, StudentCourseSql.FOR_STAFF_COHORT);
    }

    private List<GradeDto> readGrades(Connection c, long student, int year, String cohort) throws SQLException {
        String sql = cohort + GRADES + "SELECT * FROM evaluated WHERE student_id=? ORDER BY period,subject_name,subject_id";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, year);
            st.setLong(2, student);
            st.setLong(3, student);
            try (ResultSet r = st.executeQuery()) {
                List<GradeDto> rows = new ArrayList<>();
                while (r.next()) {
                    BigDecimal score = r.getBigDecimal("score");
                    rows.add(new GradeDto(r.getInt("period"), r.getLong("subject_id"), r.getString("subject_name"), r.getString("requirement"),
                            r.getString("state"), score, r.getString("band"), r.getObject("standing", Integer.class),
                            r.getInt("population"), r.getBigDecimal("mean_score"), r.getBigDecimal("deviation")));
                }
                return rows;
            }
        }
    }
}
