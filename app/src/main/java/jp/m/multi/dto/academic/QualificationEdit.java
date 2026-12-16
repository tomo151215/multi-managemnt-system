package jp.m.multi.dto.academic;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Set;

/** 要件 9、DBML 10。更新時は受験を識別する生徒・資格・受験回を変更しない。 */
public record QualificationEdit(long student, long qualification, long attempt, Long id, Long version,
        LocalDate exam, String result, boolean checked, LocalDate acquired, String expiry, LocalDate expires,
        String remarks) {
    public QualificationEdit {
        if (student < 1 || qualification < 1 || attempt < 1 || attempt > 4294967295L
                || (id == null) != (version == null) || id != null && (id < 1 || version < 0)) {
            throw new IllegalArgumentException("生徒・資格・受験回の指定を確認してください。");
        }
        if (exam == null || exam.isBefore(LocalDate.of(1000, 4, 1)) || exam.isAfter(LocalDate.of(9999, 3, 31))
                || acquired != null && acquired.getYear() > 9999
                || expires != null && (expires.getYear() < 1000 || expires.getYear() > 9999)) {
            throw new IllegalArgumentException("受験日・取得日・有効期限日を確認してください。");
        }
        if (result == null || !Set.of("PASSED", "PENDING", "FAILED").contains(result)
                || expiry != null && !Set.of("LIMITED", "UNLIMITED").contains(expiry)) {
            throw new IllegalArgumentException("受験結果と期限区分を確認してください。");
        }
        if (result.equals("PASSED") && !checked) {
            result = "PENDING";
            acquired = null;
        }
        if (result.equals("PASSED")) {
            if (acquired == null || expiry == null || expiry.equals("LIMITED") && expires == null) {
                throw new IllegalArgumentException("合格の確定には取得日と期限区分、有期限の場合は有効期限日が必要です。");
            }
        } else if (acquired != null) {
            throw new IllegalArgumentException("取得日を登録できるのは合格確定時のみです。");
        }
        if (expires != null && !"LIMITED".equals(expiry)) {
            throw new IllegalArgumentException("有効期限日を指定する場合は有期限を選択してください。");
        }
        if (acquired != null && (acquired.isBefore(exam) || expires != null && expires.isBefore(acquired))) {
            throw new IllegalArgumentException("受験日、取得日、有効期限日の順になるように入力してください。");
        }
        if (remarks != null && remarks.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new IllegalArgumentException("備考が長すぎます。内容を短くしてください。");
        }
    }
}
