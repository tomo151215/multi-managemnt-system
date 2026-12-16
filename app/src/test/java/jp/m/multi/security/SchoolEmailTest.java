package jp.m.multi.security;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SchoolEmailTest {
    @Test void acceptsDemoIdsAndPublicMailSymbols() {
        for (String address : List.of("student1.demo@student.multi-m.ac.jp", "staff10.demo@teacher.multi-m.ac.jp",
                "A+B.C!#$%&'*/=?^_{|}~-@Example.ac.jp")) assertTrue(SchoolEmail.isValid(address), address);
    }

    @Test void followsLocalPartDomainAndTotalLengthLimits() {
        String label = "b".repeat(63);
        String address = "a".repeat(64) + "@" + label + "." + label + "." + "c".repeat(61);
        assertEquals(254, address.length());
        assertTrue(SchoolEmail.isValid(address));
        assertFalse(SchoolEmail.isValid(address + "a"));
        assertFalse(SchoolEmail.isValid("a".repeat(65) + "@example.jp"));
        assertFalse(SchoolEmail.isValid("a@" + label + "b.jp"));
    }

    @Test void rejectsInvalidRecipients() {
        assertFalse(SchoolEmail.isValid(null));
        for (String address : List.of("a@school", "a@@school.jp", ".a@school.jp", "a.@school.jp", "a..b@school.jp",
                "a b@school.jp", "Ａ@school.jp", "a@ｓchool.jp", "a@-school.jp", "a@school-.jp", "a@school..jp",
                "a@school.jp\n", "a,b@school.jp", "a@school.jp,b@school.jp")) {
            assertFalse(SchoolEmail.isValid(address), address);
        }
    }
}
