package jp.m.multi.service.academic;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import jp.m.multi.dao.academic.StudentAttendanceDao.Count;
import jp.m.multi.dao.academic.StudentAttendanceDao.Plan;
import jp.m.multi.dto.academic.AttendanceDto.Segment;
import jp.m.multi.dto.academic.AttendanceDto.Subject;

final class AttendanceReport {
    private AttendanceReport() { }

    static boolean credited(Count count) {
        return "PRESENT".equals(count.status()) || "EXCUSED".equals(count.status());
    }

    static List<Subject> subjects(List<Plan> plans, List<Count> counts,
            LocalDate nextMonday, LocalDate until) {
        Map<Long,List<Plan>> bySubject = plans.stream().collect(Collectors.groupingBy(Plan::subject));
        Map<Long,List<Count>> actual = counts.stream().filter(Count::countable)
                .collect(Collectors.groupingBy(Count::subject));
        List<Subject> result = new ArrayList<>();
        bySubject.forEach((id, rows) -> result.add(subject(rows, actual.getOrDefault(id, List.of()),
                nextMonday, until)));
        result.sort(Comparator.comparing(Subject::name).thenComparingInt(Subject::total));
        return result;
    }

    private static Subject subject(List<Plan> rows, List<Count> counts,
            LocalDate nextMonday, LocalDate until) {
        String name = "";
        boolean ready = rows.stream().allMatch(Plan::enrollmentReady);
        List<Segment> segments = new ArrayList<>();
        int remaining = 0;
        // 各学期の版を開始日順に検査。予測週が1件もない場合も「0週」と「未設定」を区別する。
        for (int term : List.of(1, 2)) {
            LocalDate coveredUntil = null;
            LocalDate termEnd = null;
            for (Plan row : rows) {
                if (row.term() != term || !row.enrolled()) continue;
                name = row.name();
                if (row.start().isAfter(until)) continue;
                termEnd = row.end().isBefore(until) ? row.end() : until;
                if (!row.timetableReady() || row.validFrom() == null) {
                    ready = false;
                    continue;
                }
                if (row.validFrom().isAfter(termEnd)) continue;
                LocalDate expectedStart = coveredUntil == null ? row.start() : coveredUntil.plusDays(1);
                if (!row.validFrom().equals(expectedStart)) ready = false;
                coveredUntil = row.validTo();
                LocalDate end = row.validTo().isBefore(termEnd) ? row.validTo() : termEnd;
                LocalDate from = row.validFrom().isAfter(nextMonday) ? row.validFrom() : nextMonday;
                LocalDate monday = from.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
                int weeks = (int) Math.max(0, (ChronoUnit.DAYS.between(monday, end) + 1) / 7);
                if (weeks != row.registeredWeeks()) ready = false;
                Segment segment = new Segment(term, row.validFrom(), end, row.periods(),
                        row.teachingWeeks(), weeks, row.registeredWeeks());
                segments.add(segment);
                remaining += segment.getRemaining();
            }
            // 異動日以降の版しかない場合も、在籍期間の予測は未設定。
            if (termEnd != null && (coveredUntil == null || coveredUntil.isBefore(termEnd))) ready = false;
        }
        int total = 0;
        int recognized = 0;
        int absent = 0;
        // 残り予測0でも、今週の予定授業や授業全体が未確定の実績があれば年度確定にしない。
        boolean complete = ready && remaining == 0;
        for (Count count : counts) {
            // 行事の一括確定では後続時限にも保存済み出欠がある。終了するまでは年度末判定を保留する。
            if (count.unfinished()) complete = false;
            if (count.status() == null) {
                complete = false;
            } else {
                total += count.lessons();
                if (credited(count)) recognized += count.lessons();
                if ("ABSENT".equals(count.status())) absent += count.lessons();
            }
        }
        return new Subject(name, total, recognized, remaining, absent, ready, complete, List.copyOf(segments));
    }
}
