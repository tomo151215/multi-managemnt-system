package jp.m.multi.dao.auth;

import java.sql.Connection;
import java.sql.SQLException;

import jp.m.multi.dto.auth.AccountAuthDto;
import jp.m.multi.dto.auth.AccountStatusDto;
import jp.m.multi.dto.auth.LoginUserDto;

public interface AccountDao {
    AccountAuthDto findBySchoolEmail(Connection connection, String email) throws SQLException;
    AccountAuthDto findAuthById(Connection connection, long accountId) throws SQLException;
    AccountStatusDto findStatusById(Connection connection, long accountId) throws SQLException;
    boolean updatePassword(Connection connection, LoginUserDto user, String expectedHash, String newHash)
            throws SQLException;
}
