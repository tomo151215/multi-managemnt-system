package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import java.util.List;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.timetable.WeeklyDao;
import jp.m.multi.dto.academic.EnrollmentPage;
import jp.m.multi.dto.academic.EnrollmentPage.Course;
import jp.m.multi.dto.academic.EnrollmentPage.Student;
import jp.m.multi.dto.academic.EnrollmentPage.Subject;
import jp.m.multi.dto.academic.EnrollmentPage.Term;

public final class EnrollmentDao {
    private static final String LABEL = "CONCAT(a.department_name,' / ',a.course_name,' ',a.grade_level,'年 ',a.class_name)";

    public Student student(Connection c, long id, boolean lock) throws SQLException {
        return Jdbc.query(c, """
                SELECT s.student_id,s.student_number,CONCAT(s.family_name,' ',s.given_name),x.exit_on,s.row_version
                FROM student s LEFT JOIN student_exit x USING(student_id) WHERE s.student_id=?
                """ + (lock ? " FOR UPDATE" : ""), r -> new Student(id, r.getString(2), r.getString(3),
                r.getObject(4, LocalDate.class), r.getLong(5)), id).stream().findFirst().orElseThrow();
    }

    public List<Term> terms(Connection c, long student, boolean lock) throws SQLException {
        return Jdbc.query(c, """
                SELECT t.term_id,t.year_no,t.term_no,t.starts_on,t.ends_on,t.row_version,
                       m.term_curriculum_id,%s,m.status_code,m.row_version
                FROM school_term t LEFT JOIN student_membership m ON m.term_id=t.term_id AND m.student_id=?
                LEFT JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
                LEFT JOIN annual_curriculum a ON a.curriculum_id=tc.curriculum_id
                ORDER BY t.starts_on DESC
                """.formatted(LABEL) + sharedLock(lock), r -> new Term(r.getLong(1), r.getInt(2), r.getInt(3),
                r.getObject(4, LocalDate.class), r.getObject(5, LocalDate.class), r.getLong(6),
                r.getLong(7), r.getString(8), r.getString(9), r.getLong(10)), student);
    }

    public List<Course> courses(Connection c, Term term, boolean lock) throws SQLException {
        return Jdbc.query(c, """
                SELECT tc.term_curriculum_id,%s,tc.row_version,a.row_version,tc.enrollment_ready,tc.timetable_ready,
                       EXISTS (SELECT 1 FROM homeroom_assignment h WHERE h.class_id=a.class_id AND h.starts_on<=?)
                FROM term_curriculum tc JOIN annual_curriculum a USING(curriculum_id,year_no)
                WHERE tc.term_id=? ORDER BY a.department_name,a.course_name,a.grade_level
                """.formatted(LABEL) + sharedLock(lock), r -> new Course(r.getLong(1), r.getString(2),
                r.getLong(3), r.getLong(4), r.getBoolean(5), r.getBoolean(6), r.getBoolean(7)),
                term.start(), term.id());
    }

    public List<Subject> subjects(Connection c, long student, long course, boolean lock) throws SQLException {
        // 非開講 (0) は除外し、未設定 (NULL) と開講予定だが開講行のない科目は画面に残す。
        return Jdbc.query(c, """
                SELECT o.offering_id,a.subject_name,o.requirement,e.student_id IS NOT NULL,
                       o.row_version,e.row_version,a.row_version
                FROM term_curriculum tc JOIN school_term t USING(term_id)
                JOIN annual_subject a ON a.curriculum_id=tc.curriculum_id
                LEFT JOIN subject_offering o ON o.term_curriculum_id=tc.term_curriculum_id AND o.subject_id=a.subject_id
                LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.student_id=?
                WHERE tc.term_curriculum_id=? AND COALESCE(IF(t.term_no=1,a.first_planned,a.second_planned),1)=1
                ORDER BY a.subject_id
                """ + sharedLock(lock), r -> new Subject(r.getLong(1), r.getString(2), r.getString(3),
                r.getBoolean(4), r.getLong(5), r.getLong(6), r.getLong(7)), student, course);
    }

    private void insertMembership(Connection c, long student, Term term, long course, String status) throws SQLException {
        Jdbc.update(c, """
                INSERT INTO student_membership(student_id,term_id,term_curriculum_id,status_code) VALUES(?,?,?,?)
                """, student, term.id(), course, status);
    }

    private void updateMembership(Connection c, long student, Term term, long course, String status) throws SQLException {
        int count = Jdbc.update(c, """
                UPDATE student_membership SET term_curriculum_id=?,status_code=?,row_version=row_version+1
                WHERE student_id=? AND term_id=? AND term_curriculum_id=? AND row_version=? AND status_code=?
                """, course, status, student, term.id(), term.courseId(), term.membershipVersion(), term.status());
        if (count != 1) throw new ConcurrentModificationException("所属が更新されました。再表示してください。");
    }

    /** 本人の履修を親とする名簿を先に外す。成績・確定済み名簿・出欠は削除しない。 */
    public void apply(Connection c, EnrollmentPage page, List<Subject> changes) throws SQLException {
        long student = page.student().id();
        long course = page.course().id();
        var term = page.term();
        if ("LEAVE".equals(page.status())) checkLeave(c,student,term.start(),term.end());
        var lessons = lockLessons(c, student, changes, term.start(), page.student().exitOn());
        for (Subject subject : changes) {
            if (!subject.enrolled()) continue;
            if (!page.isCorrection() && !"ELECTIVE".equals(subject.requirement())) {
                throw new IllegalArgumentException("必修科目の履修は取り消せません。");
            }
            Jdbc.update(c, "DELETE FROM lesson_student WHERE student_id=? AND offering_id=?", student, subject.id());
            int count = Jdbc.update(c, """
                    DELETE FROM enrollment WHERE offering_id=? AND student_id=? AND term_curriculum_id=?
                      AND term_id=? AND row_version=?
                    """, subject.id(), student, term.courseId(), term.id(), subject.enrollmentVersion());
            if (count != 1) throw new ConcurrentModificationException("履修が更新されました。再表示してください。");
        }
        if (term.courseId() == 0) insertMembership(c, student, term, course, page.status());
        else updateMembership(c, student, term, course, page.status());
        for (Subject subject : changes) {
            if (subject.enrolled()) continue;
            Jdbc.update(c, """
                    INSERT INTO enrollment(offering_id,student_id,term_curriculum_id,term_id) VALUES(?,?,?,?)
                    """, subject.id(), student, course, term.id());
            addToRoster(c, student, subject.id(), term.start(), page.student().exitOn());
        }
        if (!changes.isEmpty()) checkTimetable(c, course);
        checkLessons(c, lessons);
    }

    // 授業日の席に合わせ、未割当でも名簿に含める。別の生徒の割当や名簿は作り直さない。
    private void addToRoster(Connection c, long student, long offering, LocalDate from, LocalDate exit) throws SQLException {
        Jdbc.update(c, """
                INSERT INTO lesson_student(lesson_id,student_id,offering_id,layout_id,row_no,col_no)
                SELECT l.lesson_id,?,l.offering_id,a.layout_id,a.row_no,a.col_no FROM lesson l
                LEFT JOIN seat_assignment a ON a.layout_id=l.layout_id AND a.student_id=?
                    AND l.day_date BETWEEN a.valid_from AND COALESCE(a.valid_to,'9999-12-31')
                WHERE l.offering_id=? AND l.day_date>=? AND l.day_date<COALESCE(?,'9999-12-31')
                """, student, student, offering, from, exit);
    }

    /** 卒業・退学日の新規登録と訂正で、在籍期間が変わる授業の本人分だけを調整する。 */
    void adjustRosters(Connection c, long student, LocalDate previous, LocalDate exit) throws SQLException {
        if (exit.equals(previous)) return;
        boolean extend = previous != null && previous.isBefore(exit);
        LocalDate from = extend ? previous : exit;
        LocalDate until = extend ? exit : previous;
        record Offering(long id, long course) { }
        // 開講行をロックし、異動前の状態での並行生成を防ぐ。
        var offerings = Jdbc.query(c, """
                SELECT o.offering_id,e.term_curriculum_id FROM enrollment e
                JOIN subject_offering o ON o.offering_id=e.offering_id JOIN school_term t ON t.term_id=e.term_id
                WHERE e.student_id=? AND t.ends_on>=? AND t.starts_on<COALESCE(?,'9999-12-31')
                ORDER BY o.offering_id FOR UPDATE
                """, r -> new Offering(r.getLong(1), r.getLong(2)), student, from, until);
        if (offerings.isEmpty()) return;
        var lessons = lockRosterRange(c, offerings.stream().map(Offering::id).toArray(), from, until);
        if (!extend) {
            if (lessons.isEmpty()) return;
            try (var delete = c.prepareStatement("DELETE FROM lesson_student WHERE student_id=? AND lesson_id=?")) {
                for (var lesson : lessons) {
                    delete.setLong(1, student);
                    delete.setLong(2, lesson.id());
                    delete.addBatch();
                }
                requireRosterUpdates(delete.executeBatch());
            }
            bumpVersions(c, lessons);
            return;
        }
        for (long offering : lessons.stream().map(Lesson::offering).distinct().toList()) {
            addToRoster(c, student, offering, from, until);
        }
        for (long course : offerings.stream().map(Offering::course).distinct().toList()) checkTimetable(c, course);
        checkLessons(c, lessons);
    }

    /** 先に選考を登録していた場合も、休学期間との矛盾を作らない。既存の予定や予約は削除しない。 */
    public static void checkLeave(Connection c,long student,LocalDate start,LocalDate end) throws SQLException {
        if (!Jdbc.query(c,"""
                SELECT 1 FROM job_application j JOIN selection_step s USING(application_id)
                WHERE j.student_id=? AND COALESCE(s.starts_at,s.ends_at)<?
                  AND (COALESCE(s.starts_at,s.ends_at)>=? OR s.ends_at>?)
                LIMIT 1 FOR SHARE
                """,r->true,student,end.plusDays(1).atStartOfDay(),start.atStartOfDay(),start.atStartOfDay()).isEmpty()) {
            throw new IllegalArgumentException("休学期間と重なる選考があります。先に日程または休学期間を確認してください。");
        }
    }

    private record Lesson(long id, long offering, LocalDate day, long version, boolean protectedRecord) { }

    private List<Lesson> lockLessons(Connection c, long student, List<Subject> changes, LocalDate from,
            LocalDate exit) throws SQLException {
        if (changes.isEmpty()) return List.of();
        // tr_lesson_bi はこの行を FOR SHARE で読む。名簿を調べてから保存する間の並行生成を防ぐ。
        String parameters = String.join(",", java.util.Collections.nCopies(changes.size(), "?"));
        var ids = changes.stream().map(Subject::id).toArray();
        var rows = Jdbc.query(c, "SELECT offering_id FROM subject_offering WHERE offering_id IN ("
                + parameters + ") ORDER BY offering_id FOR UPDATE", r -> r.getLong(1), ids);
        if (rows.size() != changes.size()) {
            throw new ConcurrentModificationException("開講情報が変更されました。学期を選び直してください。");
        }
        // 0点や非公開の評価も保存済み実績。名簿を外す前に拒否し、並行登録は外部キーでも保護する。
        var gradeArgs = java.util.Arrays.copyOf(ids, ids.length + 1);
        gradeArgs[ids.length] = student;
        if (!Jdbc.query(c, "SELECT 1 FROM term_grade WHERE offering_id IN (" + parameters
                + ") AND student_id=? LIMIT 1 FOR SHARE", r -> true, gradeArgs).isEmpty()) {
            throw new IllegalArgumentException("成績が保存されている科目の所属・履修は変更できません。");
        }
        return lockRosterRange(c, ids, from, exit);
    }

    private List<Lesson> lockRosterRange(Connection c, Object[] ids, LocalDate from, LocalDate exit) throws SQLException {
        String parameters = String.join(",", java.util.Collections.nCopies(ids.length, "?"));
        var args = java.util.Arrays.copyOf(ids, ids.length + 2);
        args[ids.length] = from;
        args[ids.length + 1] = exit;
        var lessons = Jdbc.query(c, """
                SELECT l.lesson_id,l.offering_id,l.day_date,l.row_version,l.confirmed_at IS NOT NULL
                       OR EXISTS (SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id FOR SHARE)
                FROM lesson l WHERE l.offering_id IN (%s) AND l.day_date>=? AND l.day_date<COALESCE(?,'9999-12-31')
                ORDER BY l.day_date,l.lesson_id FOR UPDATE
                """.formatted(parameters), r -> new Lesson(r.getLong(1), r.getLong(2),
                r.getObject(3, LocalDate.class), r.getLong(4), r.getBoolean(5)), args);
        if (lessons.stream().anyMatch(Lesson::protectedRecord)) {
            throw new IllegalArgumentException("確定済みまたは出欠の記録がある授業の履修者は変更できません。");
        }
        return lessons;
    }

    private void requireRosterUpdates(int[] counts) {
        for (int count : counts) {
            if (count != 1 && count != java.sql.Statement.SUCCESS_NO_INFO) {
                throw new ConcurrentModificationException("授業名簿が更新されました。再表示してください。");
            }
        }
    }

    private void bumpVersions(Connection c, List<Lesson> lessons) throws SQLException {
        // 古い名簿から出欠を確定できないように授業の版も進める。
        try (var update = c.prepareStatement("""
                UPDATE lesson SET row_version=row_version+1
                WHERE lesson_id=? AND row_version=? AND confirmed_at IS NULL
                """)) {
            for (var lesson : lessons) {
                update.setLong(1, lesson.id());
                update.setLong(2, lesson.version());
                update.addBatch();
            }
            requireRosterUpdates(update.executeBatch());
        }
    }

    private void checkLessons(Connection c, List<Lesson> lessons) throws SQLException {
        if (lessons.isEmpty()) return;
        bumpVersions(c, lessons);
        try (var call = c.prepareStatement("CALL check_lesson_day(?)")) {
            for (var day : lessons.stream().map(Lesson::day).distinct().toList()) {
                call.setObject(1, day);
                call.execute();
            }
        }
    }

    private void checkTimetable(Connection c, long course) throws SQLException {
        var templates = Jdbc.query(c, """
                SELECT template_id FROM weekly_template WHERE term_curriculum_id=? ORDER BY template_id FOR UPDATE
                """, r -> r.getLong(1), course);
        // 週配置に加え、振替・追加がある日は一時的に未生成の授業も補い、時間割保存と同じ検査を通す。
        var weekly = new WeeklyDao();
        for (long template : templates) weekly.check(c, template);
    }

    // 同じ生徒の変更は student の排他ロックで直列化し、学校全体の学期・課程には共有ロックを使う。
    private static String sharedLock(boolean lock) { return lock ? " FOR SHARE" : ""; }
}
