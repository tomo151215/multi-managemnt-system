package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import jp.m.multi.dto.academic.GradeDto;

public interface StudentGradeDao {
    GradeDto.Summary summary(Connection c, long student, int year) throws SQLException;
    List<GradeDto> grades(Connection c, long student, int year) throws SQLException;
    List<GradeDto> gradesForStaff(Connection c, long student, int year) throws SQLException;
}
