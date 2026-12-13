package jp.m.multi.dto.academic;

import java.time.LocalDate;

/** 要件3.1。学校アカウント・学籍番号・画像保存キー・所属は基本情報の更新対象に含めない。 */
public record StudentEdit(long student, long version, String family, String given, String familyKana,
        String givenKana, LocalDate birthDate, String gender, String phone, String contactEmail,
        String postalCode, String address, String addressKana) {
    public StudentEdit {
        if (student <= 0 || version < 0) throw new IllegalArgumentException("対象の生徒を選択し直してください。");
        family = required(family);
        given = required(given);
        familyKana = required(familyKana);
        givenKana = required(givenKana);
        gender = optional(gender, 20, "性別");
        phone = optional(phone, 30, "電話番号");
        contactEmail = optional(contactEmail, 254, "連絡用メールアドレス");
        postalCode = optional(postalCode, 12, "郵便番号");
        address = addressLines(address, "住所");
        addressKana = addressLines(addressKana, "住所ふりがな");
        if (contactEmail != null && !contactEmail.matches("(?U)[^\\s,;<>@]+@[^\\s,;<>@]+")) {
            throw new IllegalArgumentException("連絡用メールアドレスは1件だけ正しく入力してください。");
        }
    }

    private static String required(String raw) {
        String value = optional(raw, 100, "氏名・ふりがな");
        if (value == null) throw new IllegalArgumentException("姓・名とそれぞれのふりがなを入力してください。");
        return value;
    }

    private static String optional(String raw, int limit, String label) {
        if (raw != null && raw.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(label + "に改行や制御文字は使用できません。");
        }
        return normalized(raw, limit, label);
    }

    private static String addressLines(String raw, String label) {
        if (raw == null) return null;
        // フォーム送信時のCRLFを1改行として扱い、保存時の文字数と合わせる。
        String lines = raw.replace("\r\n", "\n").replace('\r', '\n');
        if (lines.codePoints().anyMatch(ch -> ch != '\n' && Character.isISOControl(ch))) {
            throw new IllegalArgumentException(label + "に制御文字は使用できません。");
        }
        return normalized(lines, 500, label);
    }

    private static String normalized(String raw, int limit, String label) {
        if (raw == null || raw.isBlank()) return null;
        String value = raw.strip();
        if (value.codePointCount(0, value.length()) > limit) {
            throw new IllegalArgumentException(label + "は" + limit + "文字以内で入力してください。");
        }
        return value;
    }
}
