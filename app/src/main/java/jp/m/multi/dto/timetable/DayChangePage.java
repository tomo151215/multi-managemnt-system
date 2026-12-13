package jp.m.multi.dto.timetable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;

public record DayChangePage(LocalDate date, String dayKind, long version, long curriculum, List<Course> courses,
        List<Placement> placements, List<Event> events, List<Slot> slots) {
    public record Course(long id, String label, boolean ready) { }
    public record Placement(long id, long version, String label, boolean activeToday) { }
    public record Event(long id, long version, String name) { }
    public record Slot(long period, String label, long original, long content, long changeId, long version,
            String display, long event, long lesson, long lessonVersion, boolean locked) { }
    public record Edit(LocalDate date, long curriculum, String revision, int slot, String display,
            long content, long event, String eventName) { }

    /** 各配置・授業・日別変更の版を含む。権限検査・再照合は別途保存時に行う。 */
    public String revision() {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
