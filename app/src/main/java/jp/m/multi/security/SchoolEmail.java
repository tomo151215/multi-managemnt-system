package jp.m.multi.security;

import java.util.regex.Pattern;

/** 新規発行と学校配布メールへの連絡に共通の書式。既存IDの認証条件は変更しない。 */
public final class SchoolEmail {
    // HTML pattern でも使用できるよう、文字クラス中の記号の一部は16進表記にする。
    private static final String ATOM = "[A-Za-z0-9!#$%&'*+\\x2F=?^_\\x60\\x7B\\x7C\\x7D~\\x2D]+";
    private static final String LABEL = "[A-Za-z0-9](?:[A-Za-z0-9\\x2D]{0,61}[A-Za-z0-9])?";
    public static final String FORMAT = "(?=.{1,254}$)(?=.{1,64}@)" + ATOM + "(?:\\." + ATOM + ")*@"
            + LABEL + "(?:\\." + LABEL + ")+";
    private static final Pattern VALID = Pattern.compile(FORMAT);

    private SchoolEmail() { }

    public static boolean isValid(String address) {
        return address != null && address.length() <= 254 && VALID.matcher(address).matches();
    }
}
