package jp.m.multi.service.settings;

import java.util.Arrays;
import jp.m.multi.dto.settings.StudentCsv;

/** 発行結果はリクエスト内だけで使い、JSP描画後に必ず消去する。 */
public final class StudentCsvImport implements AutoCloseable {
    private final StudentCsv csv;
    private final char[][] passwords;

    StudentCsvImport(StudentCsv csv, char[][] passwords) {
        this.csv = csv;
        this.passwords = passwords;
    }

    public StudentCsv csv() { return csv; }

    public String passwordAt(int index) {
        return new String(passwords[index]);
    }

    @Override public void close() {
        for (char[] password : passwords) {
            if (password != null) Arrays.fill(password, '\0');
        }
    }
}
