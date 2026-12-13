package jp.m.multi.security;

import java.nio.CharBuffer;
import java.util.Arrays;
import java.util.regex.Pattern;

/** 本人による変更と、本人確認後の再設定で共通の規則。既存パスワードの照合には使わない。 */
public final class PasswordPolicy {
    public static final String REQUIREMENTS =
            "12文字以上で、英大文字・英小文字・数字・記号をすべて含めてください。"
            + "上限はUTF-8で72バイトです。";
    private static final Pattern SYMBOL = Pattern.compile("[\\p{P}\\p{S}]");

    private PasswordPolicy() { }

    /** 有効な場合はnull、無効な場合は秘密情報を含まないエラーを返す。 */
    public static String validate(char[] password, char[] confirmation) {
        if (password == null || password.length == 0 || confirmation == null || confirmation.length == 0) {
            return "新しいパスワードと確認用のパスワードを入力してください。";
        }
        if (!BcryptPasswordHasher.isValidPassword(password)) {
            return "新しいパスワードはUTF-8で72バイト以内にしてください。";
        }
        CharBuffer value = CharBuffer.wrap(password);
        if (Character.codePointCount(password, 0, password.length) < 12
                || value.chars().noneMatch(c -> c >= 'A' && c <= 'Z')
                || value.chars().noneMatch(c -> c >= 'a' && c <= 'z')
                || value.codePoints().noneMatch(Character::isDigit)
                || !SYMBOL.matcher(value).find()) {
            return REQUIREMENTS;
        }
        if (!Arrays.equals(password, confirmation)) {
            return "新しいパスワードと確認用のパスワードが一致しません。";
        }
        return null;
    }
}
