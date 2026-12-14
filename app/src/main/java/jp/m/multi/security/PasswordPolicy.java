package jp.m.multi.security;

import java.nio.CharBuffer;
import java.util.Arrays;
import java.util.regex.Pattern;

/** 本人による変更と、本人確認後の再設定で共通の規則。既存パスワードの照合には使わない。 */
public final class PasswordPolicy {
    public static final String REQUIREMENTS =
            "12〜72文字で、半角英字と数字をそれぞれ1文字以上含めてください。大文字・小文字は自由で、半角記号も使えます。空白は使えません。";
    // HTML pattern とサーバーで、空白を除く半角印字可能文字を同じ範囲で検査する。
    public static final String FORMAT = "(?=.*[A-Za-z])(?=.*[0-9])[!-~]{12,72}";
    private static final Pattern VALID = Pattern.compile(FORMAT);

    private PasswordPolicy() { }

    /** 有効な場合はnull、無効な場合は秘密情報を含まないエラーを返す。 */
    public static String validate(char[] password, char[] confirmation) {
        if (password == null || password.length == 0 || confirmation == null || confirmation.length == 0) {
            return "新しいパスワードと確認用のパスワードを入力してください。";
        }
        if (password.length > 72 || !VALID.matcher(CharBuffer.wrap(password)).matches()) {
            return REQUIREMENTS;
        }
        if (!Arrays.equals(password, confirmation)) {
            return "新しいパスワードと確認用のパスワードが一致しません。";
        }
        return null;
    }
}
