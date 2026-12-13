package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;

public record RecordRemoval(Target target, List<Item> items, long rows, int files, String revision) {
    public record Target(long student, long account, String number, String name, LocalDate exit,
                         String kind, boolean active, String photoKey) {}
    public record Item(String label, int count) {}
}
