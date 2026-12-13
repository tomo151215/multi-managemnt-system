package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.Set;

/** 本人の個票で選べる表示条件。生徒IDは入力として受け取らない。 */
public record StudentInfoFilter(Integer year, String tab, int term, String attendance,
        LocalDate date, String publication, int page) {
    public static final int PAGE_SIZE = 20;

    public StudentInfoFilter {
        if ((year != null && (year < 1000 || year > 9998))
                || !Set.of("profile", "attendance", "subjects", "grades", "qualifications").contains(tab)
                || term < 0 || term > 3 || (term == 3 && !tab.equals("grades"))
                || !Set.of("all", "PRESENT", "EXCUSED", "LATE", "EARLY", "ABSENT", "UNCONFIRMED").contains(attendance)
                || !Set.of("all", "public", "unpublished").contains(publication)
                || page < 1 || page > 10000) {
            throw new IllegalArgumentException("表示条件が正しくありません。");
        }
    }
}
