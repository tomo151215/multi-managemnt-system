package jp.m.multi.dto.settings;

import java.time.LocalDate;
import jp.m.multi.dto.auth.AccountType;

/** 一覧、操作確認、更新時の再検査に使う。認証用ハッシュを含めない。 */
public record AccountRow(long id, AccountType type, long profileId, String number,
        String name, String email, boolean active, String revision,
        LocalDate exitOn, String exitKind, LocalDate employmentStart,
        LocalDate employmentEnd, LocalDate today) {
    public boolean canStopStudent() {
        return type == AccountType.STUDENT && active && exitOn != null && !exitOn.isAfter(today)
                && ("GRADUATED".equals(exitKind) || "WITHDRAWN".equals(exitKind));
    }
}
