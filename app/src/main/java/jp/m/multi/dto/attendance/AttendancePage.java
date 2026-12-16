package jp.m.multi.dto.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record AttendancePage(Filter filter, String dayKind, List<Lesson> lessons, List<Entry> entries,
        List<Lesson> eventLessons, boolean overwrite, List<Student> students, List<Notice> notices,
        Student target, List<Period> periods, long version, String whole, Map<Long, String> codes) {

    public record Filter(String tab, LocalDate date, String scope, String query, String order,
            long lesson, boolean batch, long student) {
        public Filter {
            if (!Set.of("classes", "notices", "history").contains(tab)
                    || !Set.of("mine", "all").contains(scope) || !Set.of("time", "course").contains(order)
                    || date.isBefore(LocalDate.of(1000, 4, 1)) || date.isAfter(LocalDate.of(9999, 3, 31))
                    || lesson < 0 || student < 0 || (batch && lesson == 0)
                    || (tab.equals("notices") ? lesson != 0 : student != 0)) {
                throw new IllegalArgumentException("出欠の表示条件を確認してください。");
            }
        }
    }

    public record Lesson(long id, long version, int term, String period, String starts, String ends,
            String title, String teacher, long teacherId, String course, String className, String room,
            long layout, long event, int people, int saved, boolean confirmed, boolean completed) {
        public boolean isOverwrite() { return confirmed || saved > 0; }
        public String getTermName() { return term == 1 ? "前期" : "後期"; }
    }

    public record Student(long id, String number, String name) { }
    public record Period(long id, String name) { }
    public record Notice(Student student, long version, Long period, String periodName, String code) { }
    public record Pupil(Student student, int row, int col, String saved, String notice, String previous) {
        public String getCode() {
            if (saved != null) return saved;
            if (notice != null) return notice;
            if (previous == null) return "";
            return switch (previous) {
                case "LATE" -> "PRESENT";
                case "EARLY" -> "ABSENT";
                default -> previous;
            };
        }
        public String getSource() {
            if (saved != null) return "保存済み";
            if (notice != null) return "事前連絡の候補";
            return previous == null ? "未登録" : "前時限の候補";
        }
    }
    public record Position(int row, int col, boolean usable) { }
    public record Seat(Position position, Pupil pupil) { }
    public record Entry(Lesson lesson, List<Pupil> people, List<List<Seat>> rows, List<Pupil> unseated,
            boolean started) { }
    public record Mark(long student_id, String code) { }
    public record Confirmation(long lesson_id, long row_version, List<Mark> marks) { }
    public record Submission(LocalDate date, long lesson, boolean batch, boolean overwrite,
            Map<Long, Long> versions, Map<Long, Map<Long, String>> marks) { }
    public record NoticeChange(LocalDate date, long student, long version, String whole,
            Map<Long, String> codes, boolean delete) {
        public NoticeChange {
            if (date == null || date.isBefore(LocalDate.of(1000, 4, 1)) || date.isAfter(LocalDate.of(9999, 3, 31))
                    || student <= 0 || version < -1 || (delete && version < 0) || whole == null || codes == null) {
                throw new IllegalArgumentException("事前連絡の対象日・生徒・登録状況を確認してください。");
            }
        }
    }
    public int getSchoolYear() { return filter.date().minusMonths(3).getYear(); }
}
