package jp.m.multi.dto.grades;

import java.math.BigDecimal;
import java.util.Set;

public record GradeSearch(String tab, int year, int term, String scope, String student, String subject,
        BigDecimal min, BigDecimal max, String state, String band, String sort, int page) {
    public static final int PAGE_SIZE = 30;

    public GradeSearch {
        if (!Set.of("index", "registration").contains(tab) || year < 1000 || year > 9998
                || term < 0 || term > (tab.equals("index") ? 3 : 2)
                || !Set.of("all", "mine").contains(scope) || student.length() > 201 || subject.length() > 150
                || !Set.of("all", "PUBLIC", "PRIVATE", "MISSING", "INCOMPLETE", "UNAVAILABLE").contains(state)
                || !Set.of("all", "A", "B", "C", "D").contains(band)
                || !Set.of("number", "kana", "term", "subject", "high", "low", "band").contains(sort)
                || page < 1 || page > 10000) {
            throw new IllegalArgumentException("成績の検索条件を確認してください。");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new IllegalArgumentException("点数の下限は上限以下にしてください。");
        }
    }
}
