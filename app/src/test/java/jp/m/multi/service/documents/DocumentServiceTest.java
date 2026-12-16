package jp.m.multi.service.documents;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.documents.CertificatePostAction;
import jp.m.multi.dao.academic.JdbcStudentInfoDao;
import jp.m.multi.dao.documents.DocumentDao;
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
        assertThrows(SecurityException.class, () -> DocumentService.studentId(null, 31L));
        var missing=new LoginUserDto(1,0,AccountType.STUDENT,"","",1,"");
        assertThrows(SecurityException.class, () -> DocumentService.studentId(missing, null));
    }

    @Test
    void confirmationUsesRegisteredIdentityAndEscapesGmailParameters() {
        var mail = DocumentService.confirm(OWNER, page(CONTACT), FORM);
        assertEquals(CONTACT.email(), mail.recipient());
        assertTrue(mail.body().contains("情報科 情報処理 2年の田中 一郎"));
        assertTrue(mail.body().contains("A&B"));
        assertTrue(mail.url().contains("A%26B"));
        assertTrue(mail.url().contains("teacher%40example.ac.jp"));
        assertFalse(mail.copyRequired());
        assertEquals(AccessLevel.STUDENT_ONLY, new CertificatePostAction().getAccessLevel());
        assertThrows(SecurityException.class, () -> DocumentService.confirm(STAFF, page(CONTACT), FORM));
    }

    @Test
    void longCertificateMessageLeavesOnlyRecipientInUrlAndRetainsFullCopyText() {
        String purpose="提出理由".repeat(200);
        var form=new Application("成績証明書","申請先","1","2026-12-18",purpose);
        var mail=DocumentService.confirm(OWNER,page(CONTACT),form);
        assertTrue(mail.copyRequired());
        assertTrue(mail.url().endsWith("to=teacher%40example.ac.jp"));
        assertTrue(mail.body().contains(purpose));
    }

    @Test
    void invalidRecipientOrIncompleteApplicationCannotOpenGmail() {
        for (Contact contact : new Contact[] {null, new Contact("先生", "invalid", true),
                new Contact("先生", CONTACT.email(), false)}) {
            assertThrows(IllegalArgumentException.class, () -> DocumentService.confirm(OWNER, page(contact), FORM));
        }
        for (String count : List.of("0","0000","-1","1.5","1a")) {
            var invalid = new Application("卒業見込み証明書", "A", count, "2026-12-17", "応募");
            assertThrows(IllegalArgumentException.class, () -> DocumentService.confirm(OWNER, page(CONTACT), invalid));
        }
        for (String address : List.of(".a@example.jp","a..b@example.jp","a@-example.jp","a@example..jp")) {
            assertNotNull(DocumentService.blockedReason(page(new Contact("担当者",address,true))));
        }
    }

    @Test
    void failedWriteDiscardsPhotoButFailureAfterCommitKeepsIt() throws SQLException {
        var source=mock(DataSource.class);
        var c=mock(Connection.class);
        when(source.getConnection()).thenReturn(c);
        var draft=draft("応募用",List.of());
        var image=new byte[40];
        var photo=new Photo("test.jpg","image/jpeg",image.length);
        var failed=new SQLException("write");
        try (var profiles=mockConstruction(JdbcStudentInfoDao.class);
             var documents=mockConstruction(DocumentDao.class);
             var storage=mockStatic(ResumePhotos.class)) {
            var service=new DocumentService(source,Clock.systemUTC());
            when(profiles.constructed().getFirst().profile(c,31,2)).thenReturn(PROFILE);
            storage.when(()->ResumePhotos.store(image)).thenReturn(photo);
            when(documents.constructed().getFirst().save(c,31,draft,photo)).thenThrow(failed).thenReturn(8L);
            assertSame(failed,assertThrows(SQLException.class,()->service.save(OWNER,null,draft,image)));
            verify(c).rollback();
            storage.verify(()->ResumePhotos.discard(photo,failed));
            storage.clearInvocations();
            doThrow(new SQLException("close")).when(c).close();
            assertThrows(SQLException.class,()->service.save(OWNER,null,draft,image));
            verify(c).commit();
            storage.verify(()->ResumePhotos.discard(any(),any()),never());
        }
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
