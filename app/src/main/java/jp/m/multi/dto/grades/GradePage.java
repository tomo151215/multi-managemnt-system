package jp.m.multi.dto.grades;

import java.time.LocalDateTime;
import java.util.List;
import jp.m.multi.dto.academic.GradeDto;

public record GradePage(List<Integer> years, List<Row> rows, boolean more) {
    public record Row(long student, String number, String name, Long offering, Long version,
            LocalDateTime published, GradeDto grade, String annualBand) { }
}
