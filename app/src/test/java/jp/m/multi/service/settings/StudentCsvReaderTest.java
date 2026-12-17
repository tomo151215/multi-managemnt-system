package jp.m.multi.service.settings;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.settings.StudentCsv;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StudentCsvReaderTest {
    private static final LocalDate TODAY = LocalDate.of(2028, 2, 29);
    private static final String HEADER = String.join(",", StudentCsv.COLUMNS);

    private static String row(int i) {
        String id = "S" + i;
        return String.join(",", id, id + "@example.invalid", "姓" + i, "名" + i,
                "せい", "めい", "", "", "", "", "", "", "");
    }

    static byte[] csv(int count) {
        String lines = IntStream.rangeClosed(1, count).mapToObj(StudentCsvReaderTest::row)
                .collect(Collectors.joining("\n"));
        return (HEADER + "\n" + lines + "\n").getBytes(UTF_8);
    }

    private static StudentCsv read(String rows) {
        return StudentCsvReader.read(("\ufeff" + HEADER + "\r\n" + rows).getBytes(UTF_8), TODAY);
    }

    private static StudentCsv withField(int index, String value) {
        String[] fields = row(1).split(",", -1);
        fields[index] = value;
        return read(String.join(",", fields));
    }

    @Test
    void parsesBomCrlfEscapedQuotesCommasDatesAndBlanks() {
        var csv = read(row(1) + "\r\n" + row(2).replace(",,,,,,,", "," + TODAY + ",,,,,\"a,b\"\"c\",") + "\r\n");
        assertEquals(List.of(), csv.issues());
        assertEquals(2, csv.rows().size());
        var row = csv.rows().getLast();
        assertEquals(3, row.line());
        assertEquals(AccountType.STUDENT, row.account().type());
        assertEquals(TODAY, row.birthDate());
        assertEquals("a,b\"c", row.address());
        assertNull(row.addressKana());
        assertNull(csv.rows().getFirst().birthDate());
    }

    @Test
    void requiresUtf8ExactHeaderAndOneToOneHundredRows() {
        assertTrue(StudentCsvReader.read(csv(100), TODAY).issues().isEmpty());
        for (byte[] input : List.of(new byte[] {(byte) 0xc0}, new byte[0],
                new byte[StudentCsv.MAX_BYTES + 1], csv(0), csv(101),
                (HEADER.replace("school_email", "email") + "\n" + row(1)).getBytes(UTF_8),
                (HEADER.replace("student_number,school_email", "school_email,student_number")
                        + "\n" + row(1)).getBytes(UTF_8))) {
            assertFalse(StudentCsvReader.read(input, TODAY).issues().isEmpty());
        }
    }

    @Test
    void rejectsMalformedCsvAndExcessColumnsWithoutSkippingBlankLines() {
        for (String line : List.of(row(1) + ",", row(1) + "\"", row(1) + "\"a\"junk", row(1) + "\"a\nb\"",
                row(1) + "\n\n" + row(2), row(1).substring(1, row(1).length() - 1))) {
            assertFalse(read(line).issues().isEmpty());
        }
    }

    @Test
    void normalizesWhitespaceRequiresFirstSixAndEnforcesCharacterLimits() {
        assertEquals("S", withField(0, " S ").rows().getFirst().account().studentNumber());
        for (int i = 0; i < 6; i++) assertFalse(withField(i, "　").issues().isEmpty());
        assertTrue(withField(2, "𠮷".repeat(100)).issues().isEmpty());
        assertFalse(withField(2, "𠮷".repeat(101)).issues().isEmpty());
        assertFalse(withField(0, "生徒").issues().isEmpty());
        assertFalse(withField(1, "a@b").issues().isEmpty());
        assertFalse(withField(9, "a@b c@d").issues().isEmpty());
        assertFalse(withField(10, "0".repeat(13)).issues().isEmpty());
        assertFalse(withField(11, "あ".repeat(501)).issues().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-02-29", "0999-12-31", "2028-03-01", "2028-2-1", "2028/02/29"})
    void requiresStrictDateThroughToday(String value) {
        assertEquals("birth_date", withField(6, value).issues().getFirst().column());
    }

    @ParameterizedTest
    @ValueSource(strings = {"=1", " +1", "-1", "@name", "\"　＝1\"", "\u00a0＋1", "a\tb", "\u202eb", "a\rb"})
    void detectsFormulaPrefixesEvenWhenQuotedAndRejectsControls(String value) {
        assertEquals("address", withField(11, value).issues().getFirst().column());
    }

    @Test
    void studentNumberIsCaseSensitiveButEmailIsNot() {
        var csv = read(row(1) + "\n" + row(1).replace("S", "s") + "\n" + row(1));
        assertEquals(List.of(3, 4, 4), csv.issues().stream().map(StudentCsv.Issue::line).toList());
        assertEquals(List.of("school_email", "student_number", "school_email"),
                csv.issues().stream().map(StudentCsv.Issue::column).toList());
    }
}
