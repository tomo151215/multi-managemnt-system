package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;

/** 生徒の個票1ページ。年度は当年度・学期所属・受験履歴から選択する。 */
public record StudentInfoDto(Profile profile, List<Integer> years, int year, LocalDate today,
        List<Membership> memberships, Membership affiliation, String status,
        AttendanceDto attendance, GradeDto.Summary gradeSummary, List<GradeDto> grades, java.util.Map<Integer,List<GradeDto>> gradeYears,
        List<Qualification> qualifications, long passes, List<QualificationName> qualificationNames, Editor editor) {

    public record Dashboard(StudentInfoDto record, CareerDigest career) { }
    public record CareerDigest(int applications, Long application, String company, String starts) { }

    public record Editor(long accountId, boolean active, long version, String family, String given,
            String familyKana, String givenKana, Long exitVersion) { }

    public record Profile(String number, String name, String kana, LocalDate birthDate,
            String gender, String phone, String email, String contactEmail, String postalCode,
            String address, String addressKana, String photoKey, LocalDate exitOn, String exitKind, boolean active) {
        public String getRecipient() {
            return contactEmail == null || contactEmail.isBlank() ? email : contactEmail.strip();
        }
    }

    public record Membership(int year, int term, LocalDate start, LocalDate end,
            String status, String department, String course, int grade, String className,
            String teacher, boolean enrollmentReady, boolean timetableReady) {
        public String getTermName() { return term == 1 ? "前期" : "後期"; }
        public String getClassLabel() {
            String gradeLabel = grade + "年";
            return className.startsWith(gradeLabel) ? className : gradeLabel + " " + className;
        }
    }

    public record QualificationName(long id, String name) { }

    public record Qualification(String name, long attempt, LocalDate examDate, String result,
            LocalDate acquired, String expiry, LocalDate expires, String remarks, long attemptId,
            long qualificationId, long version, boolean checked) {
        public int getYear() { return examDate.minusMonths(3).getYear(); }
        public boolean isPassed() { return "PASSED".equals(result); }
        public boolean isExpiredOn(LocalDate date) {
            return isPassed() && expires != null && expires.isBefore(date);
        }
    }
}
