package jp.m.multi.dao.timetable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.academic.EnrollmentDao;
import org.junit.jupiter.api.Test;

/** 要件 3.1、4.2、5。将来の時限変更と名簿の再生成は一つの取引で行う。 */
class PeriodChangeTest {
    private final Connection connection=mock(Connection.class);
    private final DataSource source=mock(DataSource.class);
    private final LocalDate start=LocalDate.of(2027,4,1);
    private final DayChangeDao changes=new DayChangeDao();

    private PreparedStatement statement(String prefix) throws SQLException {
        var statement=mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith(prefix))).thenReturn(statement);
        return statement;
    }

    private ResultSet query(String prefix) throws SQLException {
        var result=mock(ResultSet.class);
        when(statement(prefix).executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true,false);
        return result;
    }

    private ResultSet affected() throws SQLException {
        when(source.getConnection()).thenReturn(connection);
        var result=query("SELECT l.lesson_id");
        when(result.getLong(1)).thenReturn(42L);
        when(result.getObject(2,LocalDate.class)).thenReturn(start);
        when(result.getLong(3)).thenReturn(5L);
        when(result.getObject(4,Long.class)).thenReturn(6L);
        when(result.getObject(5,Long.class)).thenReturn(7L);
        when(result.getString(6)).thenReturn("EVENT");
        return result;
    }

    @Test void protectedLessonPreventsAllWrites() throws SQLException {
        when(affected().getBoolean(7)).thenReturn(true);
        var write=mock(Jdbc.Work.class);
        assertThrows(IllegalArgumentException.class,()->Jdbc.transaction(source,
                c->changes.rebuildPeriod(c,3,start,write)));
        verifyNoInteractions(write);
        verify(connection,never()).prepareStatement(startsWith("DELETE"));
        verify(connection).rollback();
    }

    @Test void conflictAfterRegenerationRollsBackPeriodRosterAndEventTogether() throws SQLException {
        affected();
        var roster=statement("DELETE FROM lesson_student");
        var lesson=statement("DELETE FROM lesson WHERE");
        when(lesson.executeUpdate()).thenReturn(1);
        var write=mock(Jdbc.Work.class);
        query("SELECT s.staff_id");
        var insert=mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith("INSERT INTO lesson("),eq(Statement.RETURN_GENERATED_KEYS)))
                .thenReturn(insert);
        when(insert.executeUpdate()).thenReturn(1);
        var keys=mock(ResultSet.class);
        when(insert.getGeneratedKeys()).thenReturn(keys);
        when(keys.next()).thenReturn(true);
        when(keys.getLong(1)).thenReturn(43L);
        var students=statement("INSERT INTO lesson_student");
        var check=statement("CALL check_lesson_day");
        var conflict=new SQLException("座席の競合","45000");
        when(check.execute()).thenThrow(conflict);
        assertSame(conflict,assertThrows(SQLException.class,()->Jdbc.transaction(source,
                c->changes.rebuildPeriod(c,3,start,write))));
        var order=inOrder(roster,lesson,write,insert,students,check,connection);
        order.verify(roster).setObject(1,42L);
        order.verify(roster).executeUpdate();
        order.verify(lesson).executeUpdate();
        order.verify(write).run(connection);
        order.verify(insert).setObject(3,6L);
        order.verify(insert).setObject(4,7L);
        order.verify(insert).setObject(5,"EVENT");
        order.verify(insert).executeUpdate();
        order.verify(students).setObject(1,43L);
        order.verify(students).executeUpdate();
        order.verify(check).setObject(1,start);
        order.verify(check).execute();
        order.verify(connection).rollback();
        verify(connection).prepareStatement(contains("JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id"),
                eq(Statement.RETURN_GENERATED_KEYS));
        verify(connection,never()).commit();
    }

    @Test void leaveConflictingWithExistingInterviewDoesNotDeletePlans() throws SQLException {
        var overlap=statement("SELECT 1 FROM job_application");
        var rows=mock(ResultSet.class);
        when(overlap.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true,false);
        var end=start.plusMonths(6).minusDays(1);
        assertThrows(IllegalArgumentException.class,()->EnrollmentDao.checkLeave(connection,4,start,end));
        verify(overlap).setObject(2,end.plusDays(1).atStartOfDay());
        verify(overlap).setObject(3,start.atStartOfDay());
        verify(connection,never()).prepareStatement(startsWith("DELETE"));
        EnrollmentDao.checkLeave(connection,4,start,end);
    }
}
