package jp.m.multi.dto.timetable;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 確認画面で提示した変更対象。確定時は画面から再入力せず、DBの現状と照合する。 */
public record CalendarPlan(Change change, Map<LocalDate, DayState> days, List<Affected> lessons, List<Affected> bookings) {
    public record DayState(String kind, long version) { }
    public record Affected(long id, long version) { }

    public record Change(LocalDate first, LocalDate last, String kind, String itemKind, String name) {
        public Change {
            if (first.isBefore(TimetableFilter.FIRST_DAY) || last.isAfter(TimetableFilter.LAST_DAY) || first.isAfter(last))
                throw new IllegalArgumentException("対象範囲の開始日と終了日を確認してください。");
            if (!Set.of("", "OPEN", "HOLIDAY", "CLOSED", "VACATION").contains(kind))
                throw new IllegalArgumentException("開校状態を選択してください。");
            itemKind = itemKind.strip();
            name = name.strip();
            if (itemKind.isEmpty() != name.isEmpty() || (kind.isEmpty() && name.isEmpty()))
                throw new IllegalArgumentException("開校状態を選択するか、予定の種別と名称の両方を入力してください。");
            if (itemKind.codePointCount(0, itemKind.length()) > 80 || name.codePointCount(0, name.length()) > 180)
                throw new IllegalArgumentException("予定種別は80文字、予定名は180文字以内で入力してください。");
        }
        public long dayCount() { return ChronoUnit.DAYS.between(first,last) + 1; }
        public boolean closes() { return !kind.isEmpty() && !kind.equals("OPEN"); }
    }
}
