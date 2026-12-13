package jp.m.multi.dto.settings;

import java.time.LocalDate;

/** アカウントの管理対象を選んだときだけ、教職員の個人情報を取得する。 */
public record StaffProfile(long accountId, String revision, AccountRegistration basic,
                           LocalDate birthDate, String gender, String phone, String contactEmail) { }
