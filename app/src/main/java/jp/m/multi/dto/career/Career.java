package jp.m.multi.dto.career;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Career {
    private Career() { }

    public record Application(long id, String student, String company, String state, LocalDate opened,
                              String memo, long version, int sequence) { }
    public record Step(long id, int orderNo, String kind, String other, String start, String end, String note,
                       String status, String result, String venue, String location, long version, boolean booked) { }
    public record Question(long id, long step, int orderNo, String question, String answer, long version) { }
    public record Detail(Application application, List<Step> steps, List<Question> questions) { }
    public record Company(long id, String name, String kana, String website, long version) { }
    public record Office(long id, String name, String prefecture, String address, long version) { }
    public record Companies(List<Company> companies, Company selected, List<Office> offices) { }
    public record Slot(long room, String roomName, String start, String end, String owner, String operator) { }
    public record Reservation(long selection, long version, String company, String student, String kind, String other,
                              LocalDateTime start, LocalDateTime end, String roomName, String date,
                              String bookedStart, String bookedEnd, boolean ended) { }
    public record Rooms(LocalDate day, String hours, List<Slot> slots, List<Slot> availability, List<Reservation> choices) { }
    public record Counts(long studentId, String student, long course, long department, long classId, int level,
                         int applications, int currentOffers, int totalOffers) { }
    public record Metric(int value, double average, double median, boolean attention) { }
    public record Statistics(String student, int size, Metric applications, Metric currentOffers, Metric totalOffers) { }
    public record Support(Counts counts,boolean applicationsLow,boolean offersLow,boolean totalLow) { }
    public record Overview(List<Application> applications, Detail detail, List<Counts> students, Statistics stats) { }

    public record Filter(String search, String state, String kind, String result, String cohort,
                         String sort, long student, long application, int page) { }
}
