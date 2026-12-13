package jp.m.multi.dao.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import jp.m.multi.dto.auth.AccountAuthDto;
import jp.m.multi.dto.auth.AccountStatusDto;
import jp.m.multi.dto.auth.LoginUserDto;

public class JdbcAccountDao implements AccountDao {
    private static final String COLUMNS =
            "a.account_id, a.account_type, a.school_email, a.is_active AS account_active, "
            + "a.profile_image_id, p.image_path AS profile_image_path, "
            + "CASE a.account_type WHEN 'STUDENT' THEN s.student_id "
            + "WHEN 'STAFF' THEN t.staff_id END AS profile_id, "
            + "CASE a.account_type WHEN 'STUDENT' THEN s.is_active "
            + "WHEN 'STAFF' THEN (t.is_active = 1 AND t.employment_status <> 'RETIRED') END AS profile_active, "
            + "CASE a.account_type WHEN 'STUDENT' THEN CONCAT(s.family_name, ' ', s.given_name) "
            + "WHEN 'STAFF' THEN CONCAT(t.family_name, ' ', t.given_name) END AS display_name ";
    private static final String ACCOUNT =
            "account a "
            + "JOIN profile_image p ON p.profile_image_id = a.profile_image_id "
            + "LEFT JOIN student s ON s.account_id = a.account_id AND s.account_type = a.account_type "
            + "LEFT JOIN staff t ON t.account_id = a.account_id AND t.account_type = a.account_type ";
    private static final String FROM = "FROM " + ACCOUNT;

    @Override
    public AccountAuthDto findBySchoolEmail(Connection connection, String email) throws SQLException {
        String sql = "SELECT a.password_hash, " + COLUMNS + FROM + "WHERE a.school_email = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            return readAuth(statement);
        }
    }

    @Override
    public AccountAuthDto findAuthById(Connection connection, long accountId) throws SQLException {
        String sql = "SELECT a.password_hash, " + COLUMNS + FROM + "WHERE a.account_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, accountId);
            return readAuth(statement);
        }
    }

    private AccountAuthDto readAuth(PreparedStatement statement) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            return result.next() ? new AccountAuthDto(map(result), result.getString("password_hash")) : null;
        }
    }

    @Override
    public AccountStatusDto findStatusById(Connection connection, long accountId) throws SQLException {
        String sql = "SELECT " + COLUMNS + FROM + "WHERE a.account_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, accountId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return map(result);
                }
            }
        }
        return null;
    }

    @Override
    public boolean updatePassword(Connection connection, LoginUserDto user, String expectedHash, String newHash)
            throws SQLException {
        // account に row_version はない。照合済みのハッシュと本人の有効状態を更新と同時に検査する。
        String sql = "UPDATE " + ACCOUNT + "SET a.password_hash = ? "
                + "WHERE a.account_id = ? AND a.account_type = ? AND a.is_active = 1 AND a.password_hash = ? "
                + "AND ((s.student_id = ? AND s.is_active = 1) "
                + "OR (t.staff_id = ? AND t.is_active = 1 AND t.employment_status <> 'RETIRED'))";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newHash);
            statement.setLong(2, user.getAccountId());
            statement.setString(3, user.getAccountType().name());
            statement.setString(4, expectedHash);
            statement.setLong(5, user.getProfileId());
            statement.setLong(6, user.getProfileId());
            return statement.executeUpdate() == 1;
        }
    }

    private AccountStatusDto map(ResultSet result) throws SQLException {
        long id = result.getLong("profile_id");
        Long profileId = Long.valueOf(id);
        if (result.wasNull()) {
            profileId = null;
        }
        return new AccountStatusDto(result.getLong("account_id"), result.getString("account_type"),
                result.getBoolean("account_active"), profileId,
                result.getBoolean("profile_active"), result.getString("display_name"),
                result.getString("school_email"), result.getLong("profile_image_id"),
                result.getString("profile_image_path"));
    }
}
