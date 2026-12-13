package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;

public record StudentDirectoryDto(int year, List<Integer> years, LocalDate today, List<Row> students, boolean more) {
    public record Row(long id, String number, String name, String kana, String recipient, int term,
            String department, String course, int grade, String className, String teacher, String status) { }
}
