package jp.m.multi.dto.academic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record AttendanceDto(int total, int credited, Map<String, Integer> counts,
        List<Lesson> history, boolean more, List<Subject> subjects, List<Lesson> activity) {
    public record Day(LocalDate date, List<Lesson> lessons) { }

    public List<Day> days(int year) {
        var grouped = activity.stream().collect(java.util.stream.Collectors.groupingBy(Lesson::date));
        var start = LocalDate.of(year, 4, 1);
        return start.datesUntil(start.plusYears(1))
                .map(date -> new Day(date, grouped.getOrDefault(date, List.of()))).toList();
    }

    public BigDecimal getPace() { return percent(credited, total); }

    public record Lesson(LocalDate date, String period, String subject, String event,
            String kind, String status, Integer credit, String starts, String ends) { }

    /** テンプレートごとの予測根拠。休暇週を引いた完全な授業週だけを扱う。 */
    public record Segment(int term, LocalDate start, LocalDate end, int periodsPerWeek,
            int teachingWeeks, int expectedWeeks, int registeredWeeks) {
        public int getRemaining() { return periodsPerWeek * teachingWeeks; }
    }

    public record Subject(String name, int total, int credited, int remaining, int absent, boolean ready,
            boolean yearClosed, List<Segment> segments) {
        public BigDecimal getPace() { return percent(credited, total); }
        public int getEstimatedTotal() { return total + remaining; }
        public int getRequired() { return (2 * getEstimatedTotal() + 2) / 3; }
        public int getStillRequired() { return Math.max(0, getRequired() - credited); }
        public int getAbsenceAllowance() { return Math.max(0, remaining - getStillRequired()); }
        public BigDecimal getRequiredRate() { return percent(getStillRequired(), remaining); }
        public boolean isProjectionBelowTarget() {
            // 表示用の小数第2位へ丸める前の値で、同ペースの認定見込みと必要数を比較する。
            return ready && total > 0 && (long) credited * getEstimatedTotal() < (long) total * getRequired();
        }
        public BigDecimal getProjectedCredit() {
            if (total == 0) return null;
            return BigDecimal.valueOf((long) credited * getEstimatedTotal())
                    .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        }
        public String getPaceLabel() {
            if (total == 0) return "実績なし";
            return 3L * credited >= 2L * total ? "基準以上" : "基準未満";
        }
        public String getOutlook() {
            if (!ready) return "設定未完了";
            if (yearClosed) return total == 0 ? "実績なし" : "年度確定・" + getPaceLabel();
            if (total == 0 && remaining == 0) return "実績なし";
            if (getStillRequired() == 0) return "見込み必要数達成";
            return getStillRequired() > remaining ? "達成困難" : "達成見込みあり";
        }
    }

    private static BigDecimal percent(int numerator, int denominator) {
        if (denominator == 0) return null;
        return BigDecimal.valueOf(100L * numerator)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }
}
