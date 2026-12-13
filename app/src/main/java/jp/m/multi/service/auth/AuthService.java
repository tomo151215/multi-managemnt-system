package jp.m.multi.service.auth;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.UUID;
import javax.sql.DataSource;
import jp.m.multi.dao.auth.AccountDao;
import jp.m.multi.dto.auth.AccountAuthDto;
import jp.m.multi.dto.auth.AccountStatusDto;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.security.PasswordHasher;
import jp.m.multi.security.BcryptPasswordHasher;
import jp.m.multi.security.PasswordPolicy;

public class AuthService {
    private final DataSource dataSource;
    private final AccountDao dao;
    private final PasswordHasher hasher;
    private final String dummyHash;

    public AuthService(DataSource dataSource, AccountDao dao, PasswordHasher hasher) {
        this.dataSource = dataSource;
        this.dao = dao;
        this.hasher = hasher;
        this.dummyHash = hasher.hash(UUID.randomUUID().toString().toCharArray());
    }

    /** 認証成功なら利用者情報、認証失敗ならnullを返す。DB障害は例外 */
    public LoginUserDto authenticate(String email, char[] password) throws SQLException {
        if (email == null || email.isBlank() || email.length() > 254) {
            return null;
        }
        if (!BcryptPasswordHasher.isValidPassword(password)) {
            return null;
        }
        String normalizedEmail = email.strip();
        if (normalizedEmail.chars().anyMatch(c -> c < 33 || c > 126)) {
            return null;
        }
        normalizedEmail = normalizedEmail.toLowerCase(Locale.ROOT);
        AccountAuthDto account;
        try (Connection connection = dataSource.getConnection()) {
            account = dao.findBySchoolEmail(connection, normalizedEmail);
        }
        // 重い照合の前にDB接続を返却します。未知のメールでもダミーで照合します。
        String hash = dummyHash;
        if (account != null) {
            hash = account.getPasswordHash();
        }

        boolean matches = hasher.verify(password, hash);
        if (!matches || account == null) {
            return null;
        }
        // 照合中の停止・再設定を反映し、変更前のパスワードでセッションを作らない。
        LoginUserDto user = account.getStatus().toActiveUser();
        if (user == null) {
            return null;
        }
        AccountAuthDto latest = readAccount(user);
        if (latest == null || !hash.equals(latest.getPasswordHash())) {
            return null;
        }
        return latest.getStatus().toActiveUser();
    }

    public LoginUserDto currentUser(long accountId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            AccountStatusDto status = dao.findStatusById(connection, accountId);
            if (status == null) {
                return null;
            }
            return status.toActiveUser();
        }
    }

    private AccountAuthDto readAccount(LoginUserDto user) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            AccountAuthDto account = dao.findAuthById(connection, user.getAccountId());
            LoginUserDto current = account == null ? null : account.getStatus().toActiveUser();
            if (current == null || current.getAccountId() != user.getAccountId()
                    || current.getAccountType() != user.getAccountType()
                    || current.getProfileId() != user.getProfileId()
                    || !current.getSchoolEmail().equalsIgnoreCase(user.getSchoolEmail())) {
                return null;
            }
            return account;
        }
    }

    /** 変更成功時はnull、失敗時は画面に表示する理由を返す。対象はセッションの本人のみ。 */
    public String changePassword(LoginUserDto user, char[] current, char[] replacement, char[] confirmation)
            throws SQLException {
        String error = PasswordPolicy.validate(replacement, confirmation);
        if (error != null) {
            return error;
        }
        String conflict = "アカウントの状態が変わりました。画面を再読み込みしてからやり直してください。";
        AccountAuthDto account = readAccount(user);
        if (account == null) {
            return conflict;
        }
        String expectedHash = account.getPasswordHash();
        if (!BcryptPasswordHasher.isValidPassword(current) || !hasher.verify(current, expectedHash)) {
            return "現在のパスワードが正しくありません。もう一度入力してください。";
        }
        String newHash = hasher.hash(replacement);
        try (Connection connection = dataSource.getConnection()) {
            return dao.updatePassword(connection, user, expectedHash, newHash) ? null : conflict;
        }
    }
}
