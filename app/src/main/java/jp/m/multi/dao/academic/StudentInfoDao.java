package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.academic.StudentDirectoryDto;
import jp.m.multi.dto.academic.AttendanceOutlook.Target;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;
import jp.m.multi.dto.academic.StudentInfoDto.QualificationName;
import jp.m.multi.dto.academic.QualificationEdit;
import jp.m.multi.dto.academic.StudentEdit;
import jp.m.multi.dto.academic.StudentInfoDto.Editor;

public interface StudentInfoDao {
    jp.m.multi.dto.academic.StudentInfoDto.CareerDigest careerDigest(Connection c, long student) throws SQLException;
    Profile profile(Connection c, long student, long account) throws SQLException;
    Profile profileForStaff(Connection c, long student) throws SQLException;
    Editor editor(Connection c, long student) throws SQLException;
    int updateProfile(Connection c, StudentEdit edit) throws SQLException;
    int updatePhoto(Connection c, long student, long version, String photoKey) throws SQLException;
    int lockForExit(Connection c, long student, long version) throws SQLException;
    boolean hasLaterRecords(Connection c, long student, LocalDate date) throws SQLException;
    void insertExit(Connection c, long student, LocalDate date, String kind) throws SQLException;
    int updateExit(Connection c, long student, LocalDate date, String kind, long version) throws SQLException;
    List<Integer> schoolYears(Connection c) throws SQLException;
    List<Target> outlookTargets(Connection c, long staff, int year, LocalDate today,
            StudentDirectoryFilter filter) throws SQLException;
    String schoolName(Connection c) throws SQLException;
    List<StudentDirectoryDto.Row> students(Connection c, long staff, int year, LocalDate today,
            StudentDirectoryFilter filter) throws SQLException;
    List<Membership> memberships(Connection c, long student, LocalDate today) throws SQLException;
    List<Integer> qualificationYears(Connection c, long student) throws SQLException;
    List<Qualification> qualifications(Connection c, long student) throws SQLException;
    List<QualificationName> qualificationNames(Connection c) throws SQLException;
    int saveQualification(Connection c, QualificationEdit edit) throws SQLException;
}
