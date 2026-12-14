package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import javax.sql.DataSource;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SchoolYearRegistrationTest {
    @ParameterizedTest
    @CsvSource({"2026,365,true", "2027,366,true", "2027,365,false", "2028,0,false"})
    void requiresEveryDateBeforeCommittingBothTerms(int year, int count, boolean complete) throws Exception {
        var source=mock(DataSource.class);
        var connection=mock(Connection.class);
        var statement=mock(PreparedStatement.class);
        var rows=mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true,false);
        when(rows.getInt(1)).thenReturn(count);
        var staff=new LoginUserDto(1,1,AccountType.STAFF,"","",1,"");
        var service=new SettingsService(source);
        var start=LocalDate.of(year,4,1);
        org.junit.jupiter.api.function.Executable register=()->service.newYear(staff,year,start,
                start.plusMonths(6).minusDays(1),start.plusMonths(6),start.plusYears(1).minusDays(1));
        if (complete) {
            assertDoesNotThrow(register);
            verify(connection).commit();
            verify(statement,times(2)).executeUpdate();
        } else {
            assertThrows(IllegalArgumentException.class,register);
            verify(connection).rollback();
            verify(connection,never()).commit();
            verify(statement).executeUpdate();
        }
    }
}
