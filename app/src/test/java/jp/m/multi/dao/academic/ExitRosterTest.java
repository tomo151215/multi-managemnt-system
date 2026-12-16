package jp.m.multi.dao.academic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import org.junit.jupiter.api.Test;

/** 要件3.1、4.2、6.3。異動日の訂正と変更範囲の名簿を同じ取引にする。 */
class ExitRosterTest {
    private final Connection c = mock(Connection.class);
    private final DataSource source = mock(DataSource.class);
    private final JdbcStudentInfoDao info = new JdbcStudentInfoDao();
    private final LocalDate previous = LocalDate.of(2027, 4, 15);
    private final LocalDate next = previous.plusDays(7);

    private PreparedStatement statement(String prefix) throws SQLException {
        var st = mock(PreparedStatement.class);
        when(c.prepareStatement(startsWith(prefix))).thenReturn(st);
        return st;
    }

    private ResultSet query(String prefix) throws SQLException {
        var rows = mock(ResultSet.class);
        when(statement(prefix).executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, false);
        return rows;
    }

    private void exit() throws SQLException {
        when(source.getConnection()).thenReturn(c);
        when(query("SELECT exit_on").getObject(1, LocalDate.class)).thenReturn(previous);
        when(statement("UPDATE student_exit").executeUpdate()).thenReturn(1);
    }

    private void lesson(boolean confirmed) throws SQLException {
        lesson(confirmed, previous);
    }

    private void lesson(boolean confirmed, LocalDate day) throws SQLException {
        exit();
        var offerings = query("SELECT o.offering_id");
        when(offerings.getLong(1)).thenReturn(9L);
        when(offerings.getLong(2)).thenReturn(10L);
        var lesson = query("SELECT l.lesson_id");
        when(lesson.getLong(1)).thenReturn(11L);
        when(lesson.getLong(2)).thenReturn(9L);
        when(lesson.getObject(3, LocalDate.class)).thenReturn(day);
        when(lesson.getLong(4)).thenReturn(2L);
        when(lesson.getBoolean(5)).thenReturn(confirmed);
    }

    @Test void extendingEnrollmentReinstatesOnlyTheStudentAndBumpsTheLessonVersion() throws SQLException {
        lesson(false);
        var roster = statement("INSERT INTO lesson_student");
        var templates = mock(ResultSet.class);
        when(statement("SELECT template_id").executeQuery()).thenReturn(templates);
        var version = statement("UPDATE lesson SET");
        when(version.executeBatch()).thenReturn(new int[]{1});
        var daily = statement("CALL check_lesson_day");
        Jdbc.transaction(source, tx -> assertEquals(1, info.updateExit(tx, 7, next, "WITHDRAWN", 3)));
        verify(roster).setObject(1, 7L);
        verify(roster).setObject(3, 9L);
        verify(roster).setObject(4, previous);
        verify(roster).setObject(5, next);
        verify(roster).executeUpdate();
        verify(version).setLong(1, 11L);
        verify(version).setLong(2, 2L);
        verify(daily).setObject(1, previous);
        verify(daily).execute();
        verify(c).commit();
    }

    @Test void existingAttendanceRollsBackTheEntireCorrection() throws SQLException {
        lesson(true);
        assertThrows(IllegalArgumentException.class, () ->
                Jdbc.transaction(source, tx -> info.updateExit(tx, 7, next, "WITHDRAWN", 3)));
        verify(c, never()).prepareStatement(startsWith("INSERT INTO lesson_student"));
        verify(c).rollback();
        verify(c, never()).commit();
    }

    @Test void correctingOnlyTheKindDoesNotChangeRosters() throws SQLException {
        exit();
        assertEquals(1, info.updateExit(c, 7, previous, "GRADUATED", 3));
        verify(c, never()).prepareStatement(startsWith("SELECT o.offering_id"));
    }

    private PreparedStatement deleteRoster() throws SQLException {
        var delete = statement("DELETE FROM lesson_student WHERE student_id=? AND lesson_id=?");
        when(delete.executeBatch()).thenReturn(new int[]{1});
        return delete;
    }

    @Test void newExitRemovesOnlyOwnUnmarkedRosterAndIncrementsTheLessonVersion() throws SQLException {
        lesson(false);
        statement("INSERT INTO student_exit");
        var delete = deleteRoster();
        var version = statement("UPDATE lesson SET");
        when(version.executeBatch()).thenReturn(new int[]{1});
        Jdbc.transaction(source, tx -> info.insertExit(tx, 7, previous, "WITHDRAWN"));
        var order = inOrder(delete, version, c);
        order.verify(delete).setLong(1, 7L);
        order.verify(delete).setLong(2, 11L);
        order.verify(delete).executeBatch();
        order.verify(version).setLong(1, 11L);
        order.verify(version).setLong(2, 2L);
        order.verify(version).executeBatch();
        order.verify(c).commit();
        verify(c, never()).prepareStatement(startsWith("DELETE FROM lesson WHERE"));
    }

    @Test void newExitWithRecordedAttendancePreservesTheEntireRoster() throws SQLException {
        lesson(true);
        statement("INSERT INTO student_exit");
        assertThrows(IllegalArgumentException.class, () ->
                Jdbc.transaction(source, tx -> info.insertExit(tx, 7, previous, "WITHDRAWN")));
        verify(c, never()).prepareStatement(startsWith("DELETE"));
        verify(c).rollback();
        verify(c, never()).commit();
    }

    @Test void earlierExitRollsBackIfLessonVersionChanged() throws SQLException {
        lesson(false, previous.minusDays(1));
        var delete = deleteRoster();
        var version = statement("UPDATE lesson SET");
        when(version.executeBatch()).thenReturn(new int[]{0});
        assertThrows(ConcurrentModificationException.class, () -> Jdbc.transaction(source,
                tx -> info.updateExit(tx, 7, previous.minusDays(1), "WITHDRAWN", 3)));
        verify(delete).executeBatch();
        verify(version).executeBatch();
        verify(c).rollback();
        verify(c, never()).commit();
    }
}
