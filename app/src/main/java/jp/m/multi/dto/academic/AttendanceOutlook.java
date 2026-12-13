package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;

public record AttendanceOutlook(int year, List<Integer> years, LocalDate today, List<Row> rows, int total) {
    public record Target(long id, String number, String name, String className, LocalDate exitOn) { }
    public record Row(Target student, AttendanceDto.Subject subject) { }
}
