package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;

public interface StudentInfoDao {
    Profile profile(Connection c, long student, long account) throws SQLException;
    List<Membership> memberships(Connection c, long student, LocalDate today) throws SQLException;
    List<Qualification> qualifications(Connection c, long student) throws SQLException;
}
