package jp.m.multi.dto.career;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;

/** 空欄、複数値、文字数超過を区別し、入力値そのものは例外に含めない。 */
public final class CareerForm {
    private final Map<String,String[]> values;
    public CareerForm(Map<String,String[]> values) { this.values=values; }

    public String value(String key,String fallback) {
        String[] submitted = values.get(key);
        if (submitted == null) return fallback;
        if (submitted.length != 1) throw new IllegalArgumentException("重複した入力項目があります。");
        return submitted[0].strip();
    }

    public String text(String key,int max,boolean required) {
        String s = value(key,"");
        if (required && s.isEmpty()) throw new IllegalArgumentException("必須項目を入力してください。");
        if (s.codePointCount(0,s.length())>max || s.getBytes(StandardCharsets.UTF_8).length>65535)
            throw new IllegalArgumentException("入力内容が長すぎます。");
        return s.isEmpty() ? null : s;
    }

    public long number(String key) { return Long.parseLong(value(key,"")); }
    public int order() {
        int n = Integer.parseInt(value("order",""));
        if (n<1) throw new IllegalArgumentException("表示順を1以上で入力してください。");
        return n;
    }

    public LocalDateTime date(String key) {
        String s = value(key,"");
        if (s.isEmpty()) return null;
        var date = LocalDateTime.parse(s);
        if (date.getYear()<1000 || date.getYear()>9999 || date.getNano()%1000!=0)
            throw new IllegalArgumentException("日時の範囲を確認してください。");
        return date;
    }
}
