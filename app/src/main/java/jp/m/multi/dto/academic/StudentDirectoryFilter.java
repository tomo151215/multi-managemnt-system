package jp.m.multi.dto.academic;

import java.util.Set;

/** 教職員用の表示条件。担当者IDはリクエストから受け取らない。 */
public record StudentDirectoryFilter(Integer year, int term, String scope, String query, String sort, int page) {
    public static final int PAGE_SIZE = 30;

    public StudentDirectoryFilter {
        query = query.strip();
        if (year != null && (year < 1000 || year > 9998) || term < 0 || term > 2
                || !Set.of("mine", "all").contains(scope)
                || !Set.of("number", "kana", "class").contains(sort)
                || query.length() > 201 || page < 1 || page > 10000) {
            throw new IllegalArgumentException("生徒一覧の検索条件を確認してください。");
        }
    }
}
