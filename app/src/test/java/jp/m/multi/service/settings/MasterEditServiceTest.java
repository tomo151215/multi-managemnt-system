package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.settings.MasterEditGetAction;
import jp.m.multi.action.settings.MasterEditPostAction;
import jp.m.multi.dao.settings.MasterEditDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.MasterEditPage.Kind;
import jp.m.multi.dto.settings.MasterEditPage.Row;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MasterEditServiceTest {
    private static final LoginUserDto STAFF = new LoginUserDto(1, 11, AccountType.STAFF, "", "", 1, "");
    private final Connection c = mock(Connection.class);
    private final DataSource source = mock(DataSource.class);
    private final MasterEditDao dao = mock(MasterEditDao.class);
    private final MasterEditService service = new MasterEditService(source, dao);

    @BeforeEach void setup() throws SQLException { when(source.getConnection()).thenReturn(c); }

    @Test void studentCannotLoadOrSave() {
        var student = new LoginUserDto(2, 22, AccountType.STUDENT, "", "", 1, "");
        assertEquals(AccessLevel.STAFF_ONLY, new MasterEditGetAction().getAccessLevel());
        assertEquals(AccessLevel.STAFF_ONLY, new MasterEditPostAction().getAccessLevel());
        assertThrows(SecurityException.class, () -> service.load(student, Kind.ROOM, "", false));
        assertThrows(SecurityException.class, () -> service.save(student, Kind.ROOM, 4, 6, "A", "CLASS"));
        verifyNoInteractions(source);
    }

    @ParameterizedTest
    @CsvSource({"DEPARTMENT,120,", "COURSE,120,1", "CLASS,100,", "SUBJECT,150,SUBJECT", "ROOM,120,CLASS",
            "QUALIFICATION,200,"})
    void boundaryAndStaleVersion(Kind kind, int length, String value) throws SQLException {
        var row = new Row(4, 6, "旧名称", value, null, null, null);
        String name = "教".repeat(length);
        when(dao.lock(c, kind, 4, 6)).thenReturn(row).thenThrow(new IllegalArgumentException());
        assertThrows(IllegalArgumentException.class, () -> service.save(STAFF, kind, 4, 6, name + "室", value));
        assertThrows(IllegalArgumentException.class, () -> service.save(STAFF, kind, 4, 6, "　", value));
        verifyNoInteractions(source);
        service.save(STAFF, kind, 4, 6, name, value);
        assertThrows(IllegalArgumentException.class, () -> service.save(STAFF, kind, 4, 6, name, value));
        verify(c).commit();
        verify(c).rollback();
        verify(dao).save(c, kind, row, name, value);
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"ROOM", "QUALIFICATION"})
    void existingBookingsOrAttemptsKeepNames(Kind kind) throws SQLException {
        String value = kind == Kind.ROOM ? "SELECTION" : null;
        var row = new Row(4, 6, "元の名称", value, null, "参照中", null);
        when(dao.lock(c, kind, 4, 6)).thenReturn(row);
        assertThrows(IllegalArgumentException.class, () -> service.save(STAFF, kind, 4, 6, "変更", value));
        verify(dao, never()).save(any(), any(), any(), any(), any());
        verify(c).rollback();
    }

    @ParameterizedTest
    @CsvSource({"COURSE,1,2", "SUBJECT,SUBJECT,HR", "ROOM,CLASS,SELECTION"})
    void cannotChangeReferencedAttributesButMayRename(Kind kind, String value, String replacement) throws SQLException {
        var row = new Row(4, 6, "元の名称", value, null, null, "使用中");
        when(dao.lock(c, kind, 4, 6)).thenReturn(row);
        assertThrows(IllegalArgumentException.class, () -> service.save(STAFF, kind, 4, 6, "変更", replacement));
        verify(c).rollback();
        service.save(STAFF, kind, 4, 6, "変更", value);
        verify(dao).save(c, kind, row, "変更", value);
        verify(c).commit();
    }

    @ParameterizedTest
    @CsvSource({"COURSE,0", "SUBJECT,CLASS", "ROOM,OTHER", "ROOM,", "QUALIFICATION,1"})
    void rejectsInvalidAttribute(Kind kind, String value) {
        assertThrows(IllegalArgumentException.class, () -> service.save(STAFF, kind, 1, 0, "変更", value));
        verifyNoInteractions(source);
    }
}
