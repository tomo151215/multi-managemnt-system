package jp.m.multi.dto.settings;

import java.time.LocalDate;
import jp.m.multi.dto.auth.AccountType;

/** 初期発行に必要な本人情報。初期パスワードと画像はサーバーが選ぶ。 */
public record AccountRegistration(AccountType type, String email, String familyName, String givenName,
        String familyKana, String givenKana, String studentNumber, String employmentType,
        String employmentStatus, LocalDate employmentStart, LocalDate statusSince, LocalDate employmentEnd) {
}
