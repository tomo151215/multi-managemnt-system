package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;

class SettingsServiceTest {
    @Test void academicYearCannotOverlapOrCrossApril() {
        var staff = new LoginUserDto(1,1,AccountType.STAFF,"","",1,"");
        var service = new SettingsService(null);
        var april = java.time.LocalDate.of(2026,4,1);
        var october = april.plusMonths(6);
        var march = april.plusYears(1).minusDays(1);
        assertThrows(IllegalArgumentException.class, () -> service.newYear(staff,2026,april,october,october,march));
        assertThrows(IllegalArgumentException.class, () -> service.newYear(staff,2026,april.minusDays(1),october.minusDays(1),october,march));
        assertThrows(IllegalArgumentException.class, () -> service.newYear(staff,2026,april,october.minusDays(1),october,march.plusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> service.register(staff,"classroom","A","OTHER"));
    }
    @Test void schoolHoursRespectDbml01() {
        assertEquals("24:00:00", SettingsService.time("24:00"));
        assertEquals("00:00:00", SettingsService.time("00:00:00"));
        for (var bad : List.of("24:01", "12:60", "09:30:60", "23:59:59.1", "-01:00"))
            assertThrows(IllegalArgumentException.class, () -> SettingsService.time(bad));
        var staff = new LoginUserDto(1,1,AccountType.STAFF,"","",1,"");
        var service = new SettingsService(null);
        assertThrows(IllegalArgumentException.class, () -> service.saveSchool(staff,"校","12:00","12:00",0));
        assertThrows(IllegalArgumentException.class, () -> service.saveSchool(staff,"校","15:00","12:00",0));
    }
    @Test void studentCannotViewOrSaveSettings() {
        var student = new LoginUserDto(1,1,AccountType.STUDENT,"","",1,"");
        var service = new SettingsService(null);
        assertThrows(SecurityException.class, () -> service.load(student, "index"));
        assertThrows(SecurityException.class, () -> service.saveContact(student, 1L, 0));
        assertThrows(SecurityException.class, () -> service.saveSchool(student,"校","09:00","10:00",0));
    }
}
