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

    public String website() {
        String site=text("website",500,false);
        if (site==null) return null;
        try {
            var uri=new java.net.URI(site);
            if (("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost()!=null && uri.getUserInfo()==null
                    && uri.getPort()!=0 && uri.getPort()<=65535) return site;
        } catch (java.net.URISyntaxException ignored) {
            // 不正URLの内容はエラー文面に含めない。
        }
        throw new IllegalArgumentException("Webサイトには http または https で始まるURLを入力してください。");
    }

    public String requestToken() {
        String value=value("token","");
        try {
            var token=java.util.UUID.fromString(value);
            if (token.toString().equalsIgnoreCase(value)) return token.toString();
        } catch (IllegalArgumentException ignored) {
            // 入力を含むパーサーの例外は返さない。
        }
        throw new IllegalArgumentException("登録画面を開き直してください。");
    }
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
