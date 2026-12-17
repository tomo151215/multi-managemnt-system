package jp.m.multi.dto.settings;

import java.time.LocalDate;
import java.util.List;

/** 行番号はヘッダーを1とする物理行。診断にはCSVの入力値を含めない。 */
public record StudentCsv(List<Row> rows, List<Issue> issues) {
    public static final int MAX_BYTES = 256 * 1024;
    public static final int MAX_ROWS = 100;
    public record Column(String name, String label, int limit, boolean required) { }
    public static final List<Column> FIELDS = List.of(
            new Column("student_number", "学籍番号", 30, true),
            new Column("school_email", "学校配布メールアドレス", 254, true),
            new Column("family_name", "姓", 100, true),
            new Column("given_name", "名", 100, true),
            new Column("family_name_kana", "姓のふりがな", 100, true),
            new Column("given_name_kana", "名のふりがな", 100, true),
            new Column("birth_date", "生年月日", 10, false),
            new Column("gender", "性別", 20, false),
            new Column("phone", "電話番号", 30, false),
            new Column("contact_email", "連絡先メールアドレス", 254, false),
            new Column("postal_code", "郵便番号", 12, false),
            new Column("address", "住所", 500, false),
            new Column("address_kana", "住所のふりがな", 500, false));
    public static final List<String> COLUMNS = FIELDS.stream().map(Column::name).toList();

    public StudentCsv {
        rows = List.copyOf(rows);
        issues = List.copyOf(issues);
    }

    public record Row(int line, AccountRegistration account, LocalDate birthDate, String gender,
            String phone, String contactEmail, String postalCode, String address, String addressKana) { }

    public record Issue(int line, String column, String message) { }

    public static StudentCsv error(int line, String message) {
        return new StudentCsv(List.of(), List.of(new Issue(line, "", message)));
    }
}
