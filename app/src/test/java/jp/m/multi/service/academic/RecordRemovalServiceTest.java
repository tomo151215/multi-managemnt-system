package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jp.m.multi.dto.academic.RecordRemoval.Target;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class RecordRemovalServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 31);
    private final RecordRemovalService service = new RecordRemovalService(null, Clock.systemUTC());

    private static Target target(LocalDate exit, boolean active) {
        return new Target(7, 9, "0012", "例", exit, "GRADUATED", active, null);
    }

    @Test void requiresBothExitAndStop() {
        assertThrows(IllegalArgumentException.class, () -> RecordRemovalService.eligible(target(null, false), TODAY));
        assertThrows(IllegalArgumentException.class, () -> RecordRemovalService.eligible(target(TODAY.plusDays(1), false), TODAY));
        assertThrows(IllegalArgumentException.class, () -> RecordRemovalService.eligible(target(TODAY.minusDays(1), true), TODAY));
        RecordRemovalService.eligible(target(TODAY, false), TODAY);
        RecordRemovalService.eligible(target(TODAY.minusYears(1), false), TODAY);
    }

    @Test void noStudentPreviewOrExecution() {
        var student = new LoginUserDto(9, 7, AccountType.STUDENT, "例", null, 1, null);
        assertThrows(SecurityException.class, () -> service.preview(student, 7));
        assertThrows(SecurityException.class, () -> service.remove(student, 7, "v", "0012", true));
    }

    @Test void requiresExplicitConfirmation() {
        var staff = new LoginUserDto(1, 1, AccountType.STAFF, "例", null, 1, null);
        assertThrows(IllegalArgumentException.class, () -> service.remove(staff, 7, "v", "0012", false));
        assertThrows(IllegalArgumentException.class, () -> service.remove(staff, 7, "v", " ", true));
        assertThrows(IllegalArgumentException.class, () -> service.remove(staff, 7, null, "0012", true));
    }

    private static void restore(String name, String previous) {
        if (previous == null) System.clearProperty(name);
        else System.setProperty(name, previous);
    }

    @Test void includesOldPhotosAndExcludesOtherStudents(@TempDir Path folder) throws Exception {
        Path records = Files.createDirectory(folder.resolve("records"));
        Path resumes = Files.createDirectory(folder.resolve("resumes"));
        String savedStudent = System.setProperty("mms.student.photos", records.toString());
        String savedResume = System.setProperty("mms.resume.photos", resumes.toString());
        try {
            String key = UUID.randomUUID() + ".jpg";
            Path current = Files.writeString(records.resolve("7-" + key), "current");
            Path old = Files.writeString(records.resolve("7-" + UUID.randomUUID() + ".png"), "previous");
            Path another = Files.writeString(records.resolve("70-" + key), "another");
            Path unrelated = Files.writeString(resumes.resolve(UUID.randomUUID() + ".jpg"), "unrelated");
            Path photo = Files.writeString(resumes.resolve(key), "resume");
            var files = new RemovalPhotos();
            var digest = MessageDigest.getInstance("SHA-256");
            assertEquals(3, files.collect(7, "records/7-" + key, List.of(key, "demo/0001.jpg"), digest));
            files.stage();
            for (Path path : List.of(current, old, photo)) assertFalse(Files.exists(path));
            files.restore();
            assertEquals("previous", Files.readString(old));
            assertEquals("current", Files.readString(current));
            assertEquals("resume", Files.readString(photo));
            files.stage();
            assertEquals(0, files.finish());
            try (var contents = Files.list(records); var remaining = Files.list(resumes)) {
                assertEquals(List.of(another), contents.toList());
                assertEquals(List.of(unrelated), remaining.toList());
            }
        } finally {
            restore("mms.student.photos", savedStudent);
            restore("mms.resume.photos", savedResume);
        }
    }

    @Test void rejectsUnexpectedKeysAndNonFiles(@TempDir Path folder) throws Exception {
        String saved = System.setProperty("mms.student.photos", folder.toString());
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var files = new RemovalPhotos();
            assertThrows(IllegalArgumentException.class, () -> files.collect(7, null, List.of("../image.jpg"), digest));
            String other = "records/8-" + UUID.randomUUID() + ".png";
            assertThrows(IllegalArgumentException.class, () -> files.collect(7, other, List.of(), digest));
            Files.createDirectory(folder.resolve("7-" + UUID.randomUUID() + ".jpg"));
            assertThrows(IOException.class, () -> files.collect(7, null, List.of(), digest));
        } finally { restore("mms.student.photos", saved); }
    }

    @Test void interruptedStagingRestoresAlreadyMovedPhotos(@TempDir Path folder) throws Exception {
        String saved = System.setProperty("mms.student.photos", folder.toString());
        try {
            Path first = Files.writeString(folder.resolve("7-00000000-0000-4000-8000-000000000001.jpg"), "first");
            Path next = Files.writeString(folder.resolve("7-00000000-0000-4000-8000-000000000002.jpg"), "next");
            var files = new RemovalPhotos();
            assertEquals(2, files.collect(7, null, List.of(), MessageDigest.getInstance("SHA-256")));
            Files.delete(next);
            assertThrows(IOException.class, files::stage);
            assertFalse(Files.exists(first));
            files.restore();
            assertEquals("first", Files.readString(first));
            try (var contents = Files.list(folder)) {
                assertEquals(List.of(first), contents.toList());
            }
        } finally { restore("mms.student.photos", saved); }
    }
}
