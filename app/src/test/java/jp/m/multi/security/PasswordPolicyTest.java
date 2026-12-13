package jp.m.multi.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {
    @ParameterizedTest
    @ValueSource(strings = {"Abcdefghij1!", "Abcdefghij1_", "Abcdefghij1+", "Abcdefghij1！"})
    void acceptsTwelveCharactersWithAllFourCategories(String value) {
        assertNull(PasswordPolicy.validate(value.toCharArray(), value.toCharArray()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Abcdefghi1!", "Abcdefghi1😀", "abcdefghij1!", "ABCDEFGHIJ1!",
            "Abcdefghijk!", "Abcdefghij12", "Abcdefghij1 ", "Abcdefghij1日"})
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
    void checksUtf8BytesBeforeHashingWithoutTruncation() {
        String boundary = "Abcd1!" + "あ".repeat(22);
        assertNull(PasswordPolicy.validate(boundary.toCharArray(), boundary.toCharArray()));
        char[] longer = (boundary + "x").toCharArray();
        assertNotNull(PasswordPolicy.validate(longer, longer));
        assertThrows(IllegalArgumentException.class, () -> new BcryptPasswordHasher().hash(longer));
    }
}
