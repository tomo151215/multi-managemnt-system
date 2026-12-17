package jp.m.multi.service.settings;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.settings.AccountAdminDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AccountRegistration;
import jp.m.multi.dto.settings.AccountRow;
import jp.m.multi.dto.settings.StaffProfile;
import jp.m.multi.dto.settings.StudentCsv;
import jp.m.multi.security.PasswordHasher;
import jp.m.multi.security.PasswordPolicy;
import jp.m.multi.security.SchoolEmail;

public final class AccountAdminService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!#$%+-=?";
    private final DataSource source;
    private final PasswordHasher hasher;
    private final AccountAdminDao dao;

    public AccountAdminService(DataSource source, PasswordHasher hasher) {
        this(source, hasher, new AccountAdminDao());
    }

    AccountAdminService(DataSource source, PasswordHasher hasher, AccountAdminDao dao) {
        this.source = source;
        this.hasher = hasher;
        this.dao = dao;
    }

    public List<AccountRow> list(LoginUserDto actor, String query, String type, String status, String sort)
            throws SQLException {
        requireStaff(actor);
        String search = query == null ? "" : query.replace(" ", "").replace("　", "");
        String role = "STUDENT".equals(type) || "STAFF".equals(type) ? type : "";
        String state = "active".equals(status) || "stopped".equals(status) ? status : "";
        try (Connection connection = source.getConnection()) {
            return dao.list(connection, search, role, state, sort == null ? "name" : sort);
        }
    }

    /** 初期パスワードは成功時だけ呼び出し元に返す。表示後の消去は呼び出し元が行う。 */
    public char[] issue(LoginUserDto actor, AccountRegistration person) throws SQLException {
        requireStaff(actor);
        if (!SchoolEmail.isValid(person.email())) {
            throw new IllegalArgumentException("学校配布メールアドレスを半角で正しく入力してください。");
        }
        validate(person);
        char[] password = newPassword();
        try {
            String hash = hasher.hash(password);
            withOperator(actor, actor.getAccountId(), (connection, rows) -> dao.create(connection, person, hash));
            return password;
        } catch (SQLException | RuntimeException e) {
            java.util.Arrays.fill(password, '\0');
            if (e instanceof SQLException sql && sql.getErrorCode() == 1062) {
                throw new IllegalArgumentException("学校配布メールアドレスまたは学籍番号が既に登録されています。");
            }
            throw e;
        }
    }

    private static char[] newPassword() {
        char[] password = new char[20];
        do {
            for (int i = 0; i < password.length; i++) {
                password[i] = ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length()));
            }
        } while (PasswordPolicy.validate(password, password) != null);
        return password;
    }

    static boolean validStudentNumber(String number) {
        return number != null && !number.isBlank() && number.matches("[ -~]{1,30}");
    }

    /** 確定時も元CSVを再検証する。BCrypt実行時はDB接続も行ロックも保持しない。 */
    public StudentCsvImport studentCsv(LoginUserDto actor, byte[] data, boolean confirm) throws SQLException {
        requireStaff(actor);
        var csv = StudentCsvReader.read(data, LocalDate.now(ZoneId.of("Asia/Tokyo")));
        var issues = new ArrayList<>(csv.issues());
        if (!csv.rows().isEmpty()) {
            try (var c = source.getConnection()) {
                issues.addAll(dao.csvConflicts(c, csv.rows()));
            }
        }
        if (!issues.isEmpty()) {
            issues.sort(java.util.Comparator.comparingInt(StudentCsv.Issue::line));
            return new StudentCsvImport(new StudentCsv(List.of(), issues), new char[0][]);
        }
        if (!confirm) return new StudentCsvImport(csv, new char[0][]);

        var passwords = new char[csv.rows().size()][];
        var result = new StudentCsvImport(csv, passwords);
        boolean committed = false;
        try {
            var hashes = new ArrayList<String>();
            for (int i = 0; i < passwords.length; i++) {
                validate(csv.rows().get(i).account());
                passwords[i] = newPassword();
                hashes.add(hasher.hash(passwords[i]));
            }
            withOperator(actor, actor.getAccountId(), (c, rows) -> {
                for (int i = 0; i < csv.rows().size(); i++) {
                    var row = csv.rows().get(i);
                    try {
                        dao.createStudent(c, row, hashes.get(i));
                    } catch (SQLException conflict) {
                        if (conflict.getErrorCode() != 1062) throw conflict;
                        throw new DuplicateStudent(row.line(), conflict);
                    }
                }
            });
            committed = true;
            return result;
        } catch (DuplicateStudent duplicate) {
            return new StudentCsvImport(StudentCsv.error(duplicate.line,
                    "学籍番号または学校配布メールが登録済みです。"), new char[0][]);
        } finally {
            if (!committed) result.close();
        }
    }

    private static final class DuplicateStudent extends RuntimeException {
        private final int line;

        DuplicateStudent(int line, SQLException cause) {
            super(null, cause);
            this.line = line;
        }
    }

    private static void validate(AccountRegistration p) {
        for (String text : new String[] {p.familyName(), p.givenName(), p.familyKana(), p.givenKana()}) {
            if (text == null || text.isBlank() || text.codePointCount(0, text.length()) > 100) {
                throw new IllegalArgumentException("姓・名とそれぞれのふりがなを100文字以内で入力してください。");
            }
        }
        if (p.type() == AccountType.STUDENT) {
            if (!validStudentNumber(p.studentNumber())) {
                throw new IllegalArgumentException("学籍番号を半角30文字以内で入力してください。");
            }
        } else if (p.type() != AccountType.STAFF
                || !("FULL_TIME".equals(p.employmentType()) || "PART_TIME".equals(p.employmentType()))
                || !("EMPLOYED".equals(p.employmentStatus()) || "ON_LEAVE".equals(p.employmentStatus()))) {
            throw new IllegalArgumentException("雇用所属区分と在籍ステータスを選択してください。");
        } else if (!validDate(p.employmentStart()) || !validDate(p.statusSince())
                || (p.employmentEnd() != null && (!validDate(p.employmentEnd())
                || p.employmentEnd().isBefore(p.employmentStart())))) {
            throw new IllegalArgumentException("在籍開始日とステータス開始日を入力し、在籍終了日は在籍開始日以降にしてください。");
        }
    }

    private static boolean validDate(LocalDate date) {
        return date != null && date.getYear() >= 1000 && date.getYear() <= 9999;
    }

    public StaffProfile staffProfile(LoginUserDto actor, long id) throws SQLException {
        requireStaff(actor);
        try (Connection c = source.getConnection()) {
            return dao.staffProfile(c, id);
        }
    }

    public void saveStaff(LoginUserDto actor, StaffProfile profile) throws SQLException {
        requireStaff(actor);
        AccountRegistration p = profile.basic();
        if (p.type() != AccountType.STAFF) throw new IllegalArgumentException("教職員を選択してください。");
        validate(p);
        if (profile.birthDate() != null && !validDate(profile.birthDate())) {
            throw new IllegalArgumentException("生年月日を確認してください。");
        }
        if (tooLong(profile.gender(), 20) || tooLong(profile.phone(), 30)) {
            throw new IllegalArgumentException("性別は20文字以内、電話番号は30文字以内で入力してください。");
        }
        if (profile.contactEmail() != null && (tooLong(profile.contactEmail(), 254)
                || !profile.contactEmail().matches("[^@\\s]+@[^@\\s]+"))) {
            throw new IllegalArgumentException("連絡用メールアドレスを254文字以内で正しく入力してください。");
        }
        update(actor, profile.accountId(), profile.revision(), (connection, target) -> {
            if (target.type() != AccountType.STAFF || !target.email().equals(p.email())) {
                throw new IllegalArgumentException("教職員のアカウントを選び直してください。");
            }
            if (p.employmentStart().isAfter(target.employmentStart())
                    && dao.assignedBefore(connection, target.profileId(), p.employmentStart())) {
                throw new IllegalArgumentException("指定した在籍開始日より前に、担任や授業の担当記録があります。");
            }
            if (p.employmentEnd() != null && (target.employmentEnd() == null
                    || p.employmentEnd().isBefore(target.employmentEnd()))) {
                requireReassignment(connection, target, p.employmentEnd());
            }
            dao.saveStaff(connection, profile);
        });
    }

    private static boolean tooLong(String value, int limit) {
        return value != null && value.codePointCount(0, value.length()) > limit;
    }

    public void resetPassword(LoginUserDto actor, long id, String revision, boolean verified,
            char[] password, char[] confirmation) throws SQLException {
        requireStaff(actor);
        if (!verified) {
            throw new IllegalArgumentException("本人確認を行ってから再設定してください。");
        }
        String error = PasswordPolicy.validate(password, confirmation);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        // 照合コストの高いハッシュ生成中はロック・接続を占有しない。
        String hash = hasher.hash(password);
        update(actor, id, revision, (connection, target) -> dao.resetPassword(connection, target.id(), hash));
    }

    public void stop(LoginUserDto actor, long id, String revision, boolean confirmed,
            AccountType type, LocalDate endDate) throws SQLException {
        requireStaff(actor);
        if (!confirmed) {
            throw new IllegalArgumentException("停止する対象と処理内容を確認してください。");
        }
        update(actor, id, revision, (connection, target) -> {
            if (target.type() != type) {
                throw new IllegalArgumentException("対象者の区分を確認してください。");
            }
            if (type == AccountType.STUDENT) {
                if (!target.canStopStudent()) {
                    throw new IllegalArgumentException("生徒のアカウントは登録済みの卒業日・退学日当日以降に手動で停止できます。");
                }
            } else if (!validDate(endDate) || endDate.isBefore(target.employmentStart())) {
                throw new IllegalArgumentException("在籍開始日以降の在籍終了日を入力してください。");
            } else {
                requireReassignment(connection, target, endDate);
            }
            dao.stop(connection, target, endDate);
        });
    }

    private void requireReassignment(Connection connection, AccountRow target, LocalDate endDate) throws SQLException {
        String homeroom = dao.homeroomAfter(connection, target.profileId(), endDate);
        LocalDate lesson = dao.firstLessonAfter(connection, target.profileId(), endDate);
        if (homeroom != null || lesson != null) {
            String work = (homeroom == null ? "" : "担任交代（" + homeroom + "）")
                    + (homeroom != null && lesson != null ? "と" : "")
                    + (lesson == null ? "" : "時間割の調整（" + lesson + "の授業以降）");
            throw new IllegalArgumentException("在籍終了日（" + endDate + "）より後に担当が残っています。先に"
                    + work + "を済ませてください。");
        }
    }

    @FunctionalInterface
    private interface Change {
        void apply(Connection connection, AccountRow target) throws SQLException;
    }

    private void update(LoginUserDto actor, long id, String revision, Change change) throws SQLException {
        withOperator(actor, id, (connection, rows) -> {
            AccountRow target = rows.stream().filter(row -> row.id() == id && row.active()
                    && row.revision().equals(revision)).findFirst().orElseThrow(() ->
                            new IllegalArgumentException("対象者の情報が変更されました。一覧から再度選択してください。"));
            change.apply(connection, target);
        });
    }

    @FunctionalInterface
    private interface Transaction {
        void run(Connection connection, List<AccountRow> rows) throws SQLException;
    }

    private void withOperator(LoginUserDto actor, long id, Transaction transaction) throws SQLException {
        Jdbc.transaction(source, connection -> {
            List<AccountRow> rows = dao.lock(connection, actor.getAccountId(), id);
            boolean allowed = rows.stream().anyMatch(row -> row.id() == actor.getAccountId()
                    && row.type() == AccountType.STAFF && row.active() && row.profileId() == actor.getProfileId());
            if (!allowed) {
                throw new SecurityException("教職員のアカウントを確認してください。");
            }
            transaction.run(connection, rows);
        });
    }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STAFF) {
            throw new SecurityException("教職員のみ利用できます。");
        }
    }
}
