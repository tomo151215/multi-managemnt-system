package jp.m.multi.dao.settings;

import static jp.m.multi.dao.Jdbc.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.settings.AccountRegistration;
import jp.m.multi.dto.settings.AccountRow;
import jp.m.multi.dto.settings.StaffProfile;
import jp.m.multi.dto.settings.StudentCsv;

public class AccountAdminDao {
    // updated_at はマイクロ秒単位。本人情報と異動の版も比較し、確認後の変更を検知する。
    private static final String SELECT = """
            SELECT a.account_id, a.account_type, a.school_email,
                   COALESCE(s.student_id, t.staff_id) AS profile_id, s.student_number,
                   CONCAT(COALESCE(s.family_name, t.family_name), ' ', COALESCE(s.given_name, t.given_name)) AS full_name,
                   CONCAT(COALESCE(s.family_name_kana, t.family_name_kana), COALESCE(s.given_name_kana, t.given_name_kana)) AS kana,
                   a.is_active = 1 AND COALESCE(s.is_active = 1, t.is_active = 1 AND t.employment_status <> 'RETIRED') AS can_login,
                   CONCAT_WS(':', a.account_id, a.updated_at, COALESCE(s.row_version, t.row_version), x.row_version) AS revision,
                   x.exit_on, x.exit_kind, t.employment_start_date, t.employment_end_date, CURRENT_DATE AS today
            FROM account a
            LEFT JOIN student s ON s.account_id = a.account_id AND s.account_type = a.account_type
            LEFT JOIN staff t ON t.account_id = a.account_id AND t.account_type = a.account_type
            LEFT JOIN student_exit x ON x.student_id = s.student_id
            WHERE (s.student_id IS NOT NULL OR t.staff_id IS NOT NULL)
            """;

    public List<AccountRow> list(Connection connection, String query, String type, String status, String sort)
            throws SQLException {
        String order = switch (sort) {
            case "email" -> "school_email";
            case "number" -> "student_number IS NULL, student_number";
            default -> "kana";
        };
        String sql = "SELECT * FROM (" + SELECT + ") people "
                + "WHERE (? = '' OR account_type = ?) AND (? = '' OR can_login = ?) "
                + "AND LOCATE(LOWER(?), LOWER(REPLACE(CONCAT_WS(' ', full_name, kana, student_number, school_email), ' ', ''))) > 0 "
                + "ORDER BY " + order + ", account_id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, type);
            statement.setString(2, type);
            statement.setString(3, status);
            statement.setBoolean(4, "active".equals(status));
            statement.setString(5, query);
            return read(statement);
        }
    }

    /** 操作者と対象者の停止・変更が前後しないよう、同じ順序で両者をロックする。 */
    public List<AccountRow> lock(Connection connection, long operatorId, long targetId) throws SQLException {
        String sql = SELECT + "AND a.account_id IN (?, ?) ORDER BY a.account_id FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, operatorId);
            statement.setLong(2, targetId);
            return read(statement);
        }
    }

    private List<AccountRow> read(PreparedStatement statement) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            List<AccountRow> rows = new ArrayList<>();
            while (result.next()) {
                rows.add(new AccountRow(result.getLong("account_id"), AccountType.valueOf(result.getString("account_type")),
                        result.getLong("profile_id"), result.getString("student_number"), result.getString("full_name"),
                        result.getString("school_email"), result.getBoolean("can_login"), result.getString("revision"),
                        result.getObject("exit_on", LocalDate.class), result.getString("exit_kind"),
                        result.getObject("employment_start_date", LocalDate.class),
                        result.getObject("employment_end_date", LocalDate.class), result.getObject("today", LocalDate.class)));
            }
            return rows;
        }
    }

    /** 初回登録・停止済み・教職員を含む一意制約と同じ範囲を、最大100行分まとめて照会する。 */
    public List<StudentCsv.Issue> csvConflicts(Connection connection, List<StudentCsv.Row> students)
            throws SQLException {
        if (students.isEmpty()) return List.of();
        String marks = String.join(",", java.util.Collections.nCopies(students.size(), "?"));
        var emails = query(connection, "SELECT school_email FROM account WHERE school_email IN (" + marks + ")",
                row -> row.getString(1).toLowerCase(Locale.ROOT).stripTrailing(),
                students.stream().map(row -> row.account().email()).toArray());
        var numbers = query(connection, "SELECT student_number FROM student WHERE student_number IN (" + marks + ")",
                row -> row.getString(1).stripTrailing(),
                students.stream().map(row -> row.account().studentNumber()).toArray());
        var issues = new ArrayList<StudentCsv.Issue>();
        for (var row : students) {
            if (numbers.contains(row.account().studentNumber()))
                issues.add(new StudentCsv.Issue(row.line(), "student_number", "登録済みです。"));
            if (emails.contains(row.account().email().toLowerCase(Locale.ROOT)))
                issues.add(new StudentCsv.Issue(row.line(), "school_email", "登録済みです。"));
        }
        return issues;
    }

    public void create(Connection connection, AccountRegistration person, String hash) throws SQLException {
        create(connection, person, hash, null);
    }

    public void createStudent(Connection connection, StudentCsv.Row row, String hash) throws SQLException {
        create(connection, row.account(), hash, row);
    }

    private void create(Connection connection, AccountRegistration person, String hash, StudentCsv.Row details)
            throws SQLException {
        String insert = """
                INSERT INTO account (school_email, password_hash, account_type, profile_image_id)
                SELECT ?, ?, ?, profile_image_id FROM profile_image WHERE is_active = 1 ORDER BY RAND() LIMIT 1
                """;
        long accountId;
        try (PreparedStatement statement = connection.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, person.email());
            statement.setString(2, hash);
            statement.setString(3, person.type().name());
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("有効なプロフィール画像がありません。画像を登録してから再度お試しください。");
            }
            try (ResultSet ids = statement.getGeneratedKeys()) {
                if (!ids.next()) {
                    throw new SQLException("Account ID not returned");
                }
                accountId = ids.getLong(1);
            }
        }
        boolean student = person.type() == AccountType.STUDENT;
        String columns = "(account_id, family_name, given_name, family_name_kana, given_name_kana, ";
        String sql = student
                ? "INSERT INTO student " + columns + "student_number, birth_date, gender, phone, contact_email, "
                  + "postal_code, address, address_kana) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                : "INSERT INTO staff " + columns + "employment_type, employment_status, employment_start_date, "
                  + "status_since, employment_end_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, accountId);
            statement.setString(2, person.familyName());
            statement.setString(3, person.givenName());
            statement.setString(4, person.familyKana());
            statement.setString(5, person.givenKana());
            if (student) {
                statement.setString(6, person.studentNumber());
                statement.setObject(7, details == null ? null : details.birthDate());
                statement.setString(8, details == null ? null : details.gender());
                statement.setString(9, details == null ? null : details.phone());
                statement.setString(10, details == null ? null : details.contactEmail());
                statement.setString(11, details == null ? null : details.postalCode());
                statement.setString(12, details == null ? null : details.address());
                statement.setString(13, details == null ? null : details.addressKana());
            } else {
                statement.setString(6, person.employmentType());
                statement.setString(7, person.employmentStatus());
                statement.setObject(8, person.employmentStart());
                statement.setObject(9, person.statusSince());
                statement.setObject(10, person.employmentEnd());
            }
            updateOne(statement);
        }
    }

    public void resetPassword(Connection connection, long accountId, String hash) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE account SET password_hash = ? WHERE account_id = ? AND is_active = 1")) {
            statement.setString(1, hash);
            statement.setLong(2, accountId);
            updateOne(statement);
        }
    }

    public StaffProfile staffProfile(Connection c, long id) throws SQLException {
        return query(c, """
                SELECT a.account_id, CONCAT_WS(':', a.account_id, a.updated_at, t.row_version) AS revision,
                       a.school_email, t.family_name, t.given_name, t.family_name_kana, t.given_name_kana,
                       t.employment_type, t.employment_status, t.employment_start_date, t.status_since,
                       t.employment_end_date, t.birth_date, t.gender, t.phone, t.contact_email
                FROM staff t JOIN account a USING(account_id,account_type)
                WHERE a.account_id = ? AND a.is_active AND t.is_active AND t.employment_status <> 'RETIRED'
                """, r -> new StaffProfile(r.getLong("account_id"), r.getString("revision"),
                new AccountRegistration(AccountType.STAFF, r.getString("school_email"), r.getString("family_name"),
                        r.getString("given_name"), r.getString("family_name_kana"), r.getString("given_name_kana"),
                        null, r.getString("employment_type"), r.getString("employment_status"),
                        r.getObject("employment_start_date", LocalDate.class), r.getObject("status_since", LocalDate.class),
                        r.getObject("employment_end_date", LocalDate.class)), r.getObject("birth_date", LocalDate.class),
                        r.getString("gender"), r.getString("phone"), r.getString("contact_email")), id)
                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("有効な教職員を選択してください。"));
    }

    public boolean assignedBefore(Connection c, long staffId, LocalDate start) throws SQLException {
        if (!query(c, """
                SELECT 1 FROM homeroom_assignment WHERE staff_id = ? AND starts_on < ? LIMIT 1 FOR SHARE
                """, r -> true, staffId, start).isEmpty()) return true;
        // 開校日は最も早い学校年度でも1000年4月1日以降。
        LocalDate first = firstLessonAfter(c, staffId, LocalDate.of(1000, 1, 1));
        return first != null && first.isBefore(start);
    }

    public void saveStaff(Connection c, StaffProfile profile) throws SQLException {
        AccountRegistration p = profile.basic();
        // 退職確定・停止の列には触れない。授業の教員名は生成時点のまま保持する。
        int rows = jp.m.multi.dao.Jdbc.update(c, """
                UPDATE staff t JOIN account a USING(account_id,account_type)
                SET t.family_name=?, t.given_name=?, t.family_name_kana=?, t.given_name_kana=?,
                    t.birth_date=?, t.gender=?, t.phone=?, t.contact_email=?, t.employment_type=?,
                    t.employment_status=?, t.status_since=?, t.employment_start_date=?, t.employment_end_date=?,
                    t.row_version=t.row_version+1
                WHERE a.account_id=? AND a.is_active AND t.is_active AND t.employment_status<>'RETIRED'
                  AND CONCAT_WS(':',a.account_id,a.updated_at,t.row_version)=?
                """, p.familyName(), p.givenName(), p.familyKana(), p.givenKana(), profile.birthDate(), profile.gender(),
                profile.phone(), profile.contactEmail(), p.employmentType(), p.employmentStatus(), p.statusSince(),
                p.employmentStart(), p.employmentEnd(), profile.accountId(), profile.revision());
        if (rows != 1) throw new IllegalArgumentException("教職員の情報が更新されました。最新の内容をご確認ください。");
    }

    /** 対象職員のロック後に照会する。次の交代日の前日、または年度末までが担任の担当期間。 */
    public String homeroomAfter(Connection connection, long staffId, LocalDate endDate) throws SQLException {
        return query(connection, """
                SELECT CONCAT(a.year_no, '年度 ', a.class_name)
                FROM homeroom_assignment h JOIN annual_class a USING(class_id)
                LEFT JOIN homeroom_assignment n ON n.class_id = h.class_id AND n.starts_on > h.starts_on
                    AND DATE_SUB(n.starts_on, INTERVAL 1 DAY) <= ?
                WHERE h.staff_id = ? AND DATE(CONCAT(a.year_no + 1, '-03-31')) > ? AND n.class_id IS NULL
                ORDER BY h.starts_on, h.class_id LIMIT 1 FOR SHARE
                """, row -> row.getString(1), endDate, staffId, endDate).stream().findFirst().orElse(null);
    }

    /** 生成済みの授業と、未生成でも当日の開校状態・変更内容から担当が決まる授業を照合する。 */
    public LocalDate firstLessonAfter(Connection connection, long staffId, LocalDate endDate) throws SQLException {
        List<LocalDate> dates = new ArrayList<>();
        dates.addAll(query(connection, """
                SELECT day_date FROM lesson WHERE staff_id = ? AND day_date > ?
                ORDER BY day_date LIMIT 1 FOR SHARE
                """, row -> row.getObject(1, LocalDate.class), staffId, endDate));
        dates.addAll(query(connection, """
                SELECT d.day_date FROM weekly_placement p JOIN weekly_template w USING(template_id)
                JOIN school_calendar d ON d.day_date BETWEEN w.valid_from AND w.valid_to
                    AND d.day_kind = 'OPEN' AND WEEKDAY(d.day_date) + 1 = p.weekday_no
                LEFT JOIN day_change x ON x.day_date = d.day_date AND x.original_placement_id = p.placement_id
                WHERE p.staff_id = ? AND d.day_date > ? AND x.change_id IS NULL
                ORDER BY d.day_date LIMIT 1 FOR SHARE
                """, row -> row.getObject(1, LocalDate.class), staffId, endDate));
        // 振替・追加では採用配置の曜日や適用期間によらず、変更先の開校日で判定する。
        dates.addAll(query(connection, """
                SELECT x.day_date FROM weekly_placement p JOIN day_change x ON x.content_placement_id = p.placement_id
                JOIN school_calendar d ON d.day_date = x.day_date AND d.day_kind = 'OPEN'
                WHERE p.staff_id = ? AND x.day_date > ?
                ORDER BY x.day_date LIMIT 1 FOR SHARE
                """, row -> row.getObject(1, LocalDate.class), staffId, endDate));
        return dates.stream().min(LocalDate::compareTo).orElse(null);
    }

    public void stop(Connection connection, AccountRow target, LocalDate endDate) throws SQLException {
        String sql = target.type() == AccountType.STUDENT
                ? "UPDATE student SET is_active = 0, row_version = row_version + 1 WHERE account_id = ? AND is_active = 1"
                : "UPDATE staff SET is_active = 0, row_version = row_version + 1, employment_status = 'RETIRED', "
                  + "employment_end_date = ?, status_since = ? WHERE account_id = ? AND is_active = 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            if (target.type() == AccountType.STAFF) {
                statement.setObject(index++, endDate);
                statement.setObject(index++, endDate);
            }
            statement.setLong(index, target.id());
            updateOne(statement);
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE account SET is_active = 0 WHERE account_id = ? AND is_active = 1")) {
            statement.setLong(1, target.id());
            updateOne(statement);
        }
    }

    private void updateOne(PreparedStatement statement) throws SQLException {
        if (statement.executeUpdate() != 1) {
            throw new IllegalArgumentException("アカウントが変更されました。一覧から再度選択してください。");
        }
    }
}
