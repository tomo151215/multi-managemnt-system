package jp.m.multi.service.settings;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.settings.AccountRegistration;
import jp.m.multi.dto.settings.StudentCsv;
import jp.m.multi.dto.settings.StudentCsv.Issue;
import jp.m.multi.dto.settings.StudentCsv.Row;
import jp.m.multi.security.SchoolEmail;

/** 1物理行1人。引用符内のカンマと二重引用符に対応。行をまたぐ値は受け付けない。 */
final class StudentCsvReader {
    private static final String FORMAT = "列数、引用符、改行を確認してください。";
    private static final String INVALID = "入力形式または文字数を確認してください。";
    private static final String UNSAFE = "制御文字と、先頭の = + - @ は使用できません。";

    private StudentCsvReader() { }

    static StudentCsv read(byte[] data, LocalDate today) {
        if (data == null || data.length == 0 || data.length > StudentCsv.MAX_BYTES) {
            return StudentCsv.error(0, "空でない256 KiB以内のCSVを選択してください。");
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        } catch (CharacterCodingException invalid) {
            return StudentCsv.error(0, "UTF-8で保存してください。");
        }
        if (text.startsWith("\ufeff")) text = text.substring(1);
        String[] lines = text.split("\\r?\\n", StudentCsv.MAX_ROWS + 3);
        if (!StudentCsv.COLUMNS.equals(fields(lines[0]))) {
            return StudentCsv.error(1, "テンプレートと同じ列名・順序で指定してください。");
        }
        int last = lines.length - 1;
        if (lines[last].isEmpty()) last--;
        if (last < 1 || last > StudentCsv.MAX_ROWS) {
            return StudentCsv.error(0, "生徒を1〜100人で指定してください。");
        }
        var rows = new ArrayList<Row>();
        var issues = new ArrayList<Issue>();
        var numbers = new HashSet<String>();
        var emails = new HashSet<String>();
        for (int i = 1; i <= last; i++) {
            List<String> fields = fields(lines[i]);
            if (fields.size() != StudentCsv.COLUMNS.size()) {
                issues.add(new Issue(i + 1, "", FORMAT));
                continue;
            }
            Row row = validate(i + 1, fields, today, numbers, emails, issues);
            if (row != null) rows.add(row);
        }
        return new StudentCsv(rows, issues);
    }

    private static Row validate(int line, List<String> fields, LocalDate today,
            Set<String> numbers, Set<String> emails, List<Issue> issues) {
        int before = issues.size();
        String[] values = new String[fields.size()];
        LocalDate birth = null;
        for (int col = 0; col < values.length; col++) {
            String raw = fields.get(col);
            String x = raw.strip();
            var field = StudentCsv.FIELDS.get(col);
            String key = field.name();
            if (unsafe(raw)) {
                issues.add(new Issue(line, key, UNSAFE));
            } else if (x.isEmpty()) {
                if (field.required()) issues.add(new Issue(line, key, "必須項目です。"));
            } else if (x.codePointCount(0, x.length()) > field.limit()) {
                issues.add(new Issue(line, key, INVALID));
            } else {
                values[col] = x;
                switch (col) {
                    case 0 -> {
                        if (!AccountAdminService.validStudentNumber(x)) issues.add(new Issue(line, key, INVALID));
                        else if (!numbers.add(x)) issues.add(new Issue(line, key, "CSV内で重複しています。"));
                    }
                    case 1 -> {
                        if (!SchoolEmail.isValid(x)) issues.add(new Issue(line, key, INVALID));
                        else if (!emails.add(x.toLowerCase(Locale.ROOT)))
                            issues.add(new Issue(line, key, "CSV内で重複しています。"));
                    }
                    case 6 -> {
                        try {
                            birth = LocalDate.parse(x);
                        } catch (DateTimeParseException ignored) {
                            // エラーには入力された日付そのものを含めない。
                        }
                        if (birth == null || birth.getYear() < 1000 || birth.isAfter(today))
                            issues.add(new Issue(line, key, "生年月日は今日以前のYYYY-MM-DDで入力してください。"));
                    }
                    case 9 -> {
                        if (!x.matches("(?U)[^\\s,;<>@]+@[^\\s,;<>@]+")) issues.add(new Issue(line, key, INVALID));
                    }
                    default -> { }
                }
            }
        }
        if (issues.size() != before) return null;
        var person = new AccountRegistration(AccountType.STUDENT, values[1], values[2], values[3],
                values[4], values[5], values[0], null, null, null, null, null);
        return new Row(line, person, birth, values[7], values[8], values[9], values[10], values[11], values[12]);
    }

    private static boolean unsafe(String raw) {
        if (raw.codePoints().anyMatch(ch -> Character.isISOControl(ch) || Character.getType(ch) == Character.FORMAT
                || ch == 0x2028 || ch == 0x2029)) return true;
        // 全角記号や非改行スペースで始まる式も検出する。保存する原文は互換変換しない。
        String normalized = Normalizer.normalize(raw, Normalizer.Form.NFKC).stripLeading();
        return !normalized.isEmpty() && "=+-@".indexOf(normalized.charAt(0)) >= 0;
    }

    private static List<String> fields(String line) {
        var fields = new ArrayList<String>();
        int pos = 0;
        while (fields.size() < StudentCsv.COLUMNS.size()) {
            var value = new StringBuilder();
            if (pos < line.length() && line.charAt(pos) == '"') {
                pos++;
                boolean closed = false;
                while (pos < line.length()) {
                    char ch = line.charAt(pos++);
                    if (ch != '"') value.append(ch);
                    else if (pos < line.length() && line.charAt(pos) == '"') {
                        value.append('"');
                        pos++;
                    } else {
                        closed = true;
                        break;
                    }
                }
                if (!closed || pos < line.length() && line.charAt(pos) != ',') return List.of();
            } else {
                while (pos < line.length() && line.charAt(pos) != ',') {
                    char ch = line.charAt(pos++);
                    if (ch == '"') return List.of();
                    value.append(ch);
                }
            }
            fields.add(value.toString());
            if (pos == line.length()) return fields;
            pos++;
        }
        return List.of();
    }
}
