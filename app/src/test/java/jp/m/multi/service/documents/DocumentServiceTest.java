package jp.m.multi.service.documents;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.documents.CertificatePostAction;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.documents.DocumentPage;
import jp.m.multi.dto.documents.DocumentPage.*;
import org.junit.jupiter.api.Test;

class DocumentServiceTest {
    private static final LoginUserDto OWNER = new LoginUserDto(2, 31, AccountType.STUDENT, "", "", 1, "");
    private static final LoginUserDto STAFF = new LoginUserDto(1, 9, AccountType.STAFF, "", "", 1, "");
    private static final Profile PROFILE = new Profile("123", "田中 一郎", "たなか いちろう", null,
            null, null, "student@example.ac.jp", null, null, null, null, null, null, null, true);
    private static final Membership TERM = new Membership(2026, 2, LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31), "ENROLLED", "情報科", "情報処理", 2, "A", null, true, true);
    private static final Contact CONTACT = new Contact("担当 教員", "teacher@example.ac.jp", true);
    private static final Application FORM = new Application("成績証明書", "A&B", "2", "2027-01-05", "応募");

    private static DocumentPage page(Contact contact) {
        return new DocumentPage(31, PROFILE, TERM, contact, List.of(), null, null, "テスト校", TERM.start());
    }

    @Test
    void onlyOwnerOrStaffWithExplicitTargetCanReadAndSave() {
        assertEquals(31, DocumentService.studentId(OWNER, null));
        assertEquals(31, DocumentService.studentId(STAFF, 31L));
        assertThrows(SecurityException.class, () -> DocumentService.studentId(OWNER, 32L));
        assertThrows(SecurityException.class, () -> DocumentService.studentId(STAFF, null));
    }

    @Test
    void confirmationUsesRegisteredIdentityAndEscapesGmailParameters() {
        var mail = DocumentService.confirm(OWNER, page(CONTACT), FORM);
        assertEquals(CONTACT.email(), mail.recipient());
        assertTrue(mail.body().contains("情報科 情報処理 2年の田中 一郎"));
        assertTrue(mail.body().contains("A&B"));
        assertTrue(mail.url().contains("A%26B"));
        assertTrue(mail.url().contains("teacher%40example.ac.jp"));
        assertEquals(AccessLevel.STUDENT_ONLY, new CertificatePostAction().getAccessLevel());
        assertThrows(SecurityException.class, () -> DocumentService.confirm(STAFF, page(CONTACT), FORM));
    }

    @Test
    void invalidRecipientOrIncompleteApplicationCannotOpenGmail() {
        for (Contact contact : new Contact[] {null, new Contact("先生", "invalid", true),
                new Contact("先生", CONTACT.email(), false)}) {
            assertThrows(IllegalArgumentException.class, () -> DocumentService.confirm(OWNER, page(contact), FORM));
        }
        var invalid = new Application("卒業見込み証明書", "A", "0", "2026-12-17", "応募");
        assertThrows(IllegalArgumentException.class, () -> DocumentService.confirm(OWNER, page(CONTACT), invalid));
    }

    @Test
    void incompleteResumeMayBeSavedWithTitleOnlyWhileEntryConstraintsStillApply() {
        assertEquals(PROFILE.name(), Resume.initial(PROFILE).fullName());
        assertDoesNotThrow(() -> DocumentService.validate(draft("応募用", List.of())));
        assertThrows(IllegalArgumentException.class, () -> DocumentService.validate(draft(" ", List.of())));
        assertThrows(IllegalArgumentException.class, () -> DocumentService.validate(draft("あ".repeat(181), List.of())));
        for (Entry entry : List.of(new Entry(0, 0, "EDUCATION", 2026, 13, null, false),
                new Entry(0, 0, "BAD", null, null, null, false),
                new Entry(0, 0, "WORK", null, null, "あ".repeat(21846), false))) {
            assertThrows(IllegalArgumentException.class, () -> DocumentService.validate(draft("応募用", List.of(entry))));
        }
    }

    private static Resume draft(String title, List<Entry> entries) {
        return new Resume(0, 0, title, null, null, null, null, null, null, null, null, null, null, null,
                null, null, entries);
    }
}
