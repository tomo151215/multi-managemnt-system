package jp.m.multi.dto.career;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Career {
    private Career() { }

    public record Application(long id, String student, String company, String state, LocalDate opened,
                              String memo, long version, int sequence, String officeName, String officeAddress) { }
    public record Step(long id, long orderNo, String kind, String other, String start, String end, String note,
                       String status, String result, String venue, String location, long version, Long room, String roomName,
                       boolean upcomingBooking) { }
    public record AvailableRoom(long room, String name, String start, String end) { }
    public record Question(long id, long step, int orderNo, String question, String answer, long version) { }
    public record Progress(String state, LocalDateTime recordedAt, Long selection) { }
    public record Detail(Application application, List<Step> steps, List<Question> questions, List<Progress> history) { }
    public record Company(long id, String name, String kana, String website, long version, List<Office> offices) { }
    public record Office(long id, String name, String prefecture, String address, long version) { }
    public record Companies(List<Company> companies, Company selected, List<Office> offices) { }
    public record Slot(long room, String roomName, String start, String end, String owner, String operator) { }
    public record Reservation(long selection, long version, String company, String student, String kind, String other,
                              LocalDateTime start, LocalDateTime end, String roomName, String date,
                              String bookedStart, String bookedEnd, boolean ended) { }
    public record Rooms(LocalDate day, String hours, List<Slot> slots, List<Slot> availability, List<Reservation> choices) { }
    public record Counts(long studentId, String student, long course, long department, long classId, int level,
                         int applications, int currentOffers, int totalOffers, long teacher) { }
    public record Metric(int value, double average, double median, boolean attention) { }
    public record Statistics(String student, int size, Metric applications, Metric currentOffers, Metric totalOffers) { }
    public record Support(Counts counts,boolean applicationsLow,boolean offersLow,boolean totalLow) { }
    public record Stage(long application,String kind,String other,String status,String result) { }
    public record Overview(List<Application> applications, Detail detail, List<Counts> students, Statistics stats,
                           java.util.Map<Long,List<Stage>> stages) { }
    // 週表の1時間区切りは表示だけ。予約できる範囲は元の連続した空き枠で保持する。
    public record TimeBlock(Slot slot, String start, String end, boolean available) { }

    public record BookingDay(LocalDate day, String hours, List<Slot> slots, List<Slot> free) {
        public List<TimeBlock> atHour(int hour) {
            var blocks = new java.util.ArrayList<TimeBlock>();
            int from = hour * 60, to = from + 60;
            for (var slot : getTimeline()) {
                int start = Math.max(from, minute(slot.start()));
                int end = Math.min(to, minute(slot.end()));
                if (start < end) {
                    blocks.add(new TimeBlock(slot, time(start), time(end), free.contains(slot)));
                }
            }
            return List.copyOf(blocks);
        }

        public List<Slot> getTimeline() {
            return java.util.stream.Stream.concat(free.stream(),slots.stream())
                    .sorted(java.util.Comparator.comparing(Slot::start)).toList();
        }
    }
    public record Week(LocalDate monday,List<BookingDay> days,List<Slot> rooms,long selected) {
        public List<Integer> getHours() {
            var slots = days.stream().flatMap(day -> day.getTimeline().stream()).toList();
            if (slots.isEmpty()) return List.of();
            int first = slots.stream().mapToInt(s -> minute(s.start())).min().orElseThrow();
            int last = slots.stream().mapToInt(s -> minute(s.end())).max().orElseThrow();
            return java.util.stream.IntStream.rangeClosed(first / 60, (last - 1) / 60).boxed().toList();
        }
    }

    private static int minute(String time) {
        return java.time.LocalTime.parse(time).toSecondOfDay() / 60;
    }

    private static String time(int minute) {
        return java.time.LocalTime.ofSecondOfDay(minute * 60L).toString();
    }

    public record Filter(String search, String state, String kind, String result, String cohort,
                         String sort, long student, long application, int page, boolean mine) {
        public boolean includes(Counts row, long teacher) {
            return !mine || row.teacher()==teacher;
        }
    }
}
