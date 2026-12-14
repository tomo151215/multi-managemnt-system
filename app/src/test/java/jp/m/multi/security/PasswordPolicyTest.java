package jp.m.multi.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {
    @ParameterizedTest
    @ValueSource(strings = {"abcdefghij12", "ABCDEFGHIJ12", "Abcdefghij1!", "Abcdefghij1_", "Abcdefghij1+", "1abc[]{}<>~="})
    void acceptsLettersAndDigitsWithOptionalSymbols(String value) {
        assertNull(PasswordPolicy.validate(value.toCharArray(), value.toCharArray()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Abcdefghi1!", "Abcdefghi1😀", "123456789012", "Abcdefghij1！",
            "Abcdefghijk!", "Abcdefghij１２", "Abcdefghij1 ", "Abcdefghij1日"})
    void rejectsShortOrIncompleteValues(String value) {
        assertNotNull(PasswordPolicy.validate(value.toCharArray(), value.toCharArray()));
    }

    @Test
    void requiresConfirmationWithNoWhitespaceNormalization() {
        char[] password = "Abcdefghij1!".toCharArray();
        assertNotNull(PasswordPolicy.validate(password, null));
        assertNotNull(PasswordPolicy.validate(null, password));
        assertNotNull(PasswordPolicy.validate(password, "Abcdefghij1! ".toCharArray()));
    }

    @Test
    void checksCharacterLimitWithoutTruncation() {
        String boundary = "1" + "a".repeat(71);
        assertNull(PasswordPolicy.validate(boundary.toCharArray(), boundary.toCharArray()));
        char[] longer = (boundary + "x").toCharArray();
        assertNotNull(PasswordPolicy.validate(longer, longer));
        assertThrows(IllegalArgumentException.class, () -> new BcryptPasswordHasher().hash(longer));
    }

    @Test
    void existingPasswordIsStillVerifiable() {
        char[] old = "Abcd1!あいうえおか".toCharArray();
        var hasher = new BcryptPasswordHasher();
        assertNotNull(PasswordPolicy.validate(old, old));
        assertTrue(hasher.verify(old, hasher.hash(old)));
    }
}
