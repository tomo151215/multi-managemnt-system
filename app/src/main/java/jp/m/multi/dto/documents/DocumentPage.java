package jp.m.multi.dto.documents;

import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;

public record DocumentPage(long studentId, Profile profile, Membership affiliation, Contact contact,
        List<Summary> resumes, Resume resume, Photo photo, String schoolName, LocalDate today) {
    public record Photo(String key, String mediaType, long bytes) { }
    public record Summary(long id, String title, LocalDate writtenOn) { }
    public record Contact(String name, String email, boolean active) { }
    public record Application(String kind, String company, String count, String neededOn, String purpose) { }
    public record Mail(String recipient, String subject, String body, String url, boolean copyRequired) { }
    public record Resume(long id, long version, String title, LocalDate writtenOn,
            String fullName, String nameKana, LocalDate birthDate, String gender, String postalCode,
            String address, String addressKana, String phone, String email, String motivation,
            String selfPr, String preferences, List<Entry> entries) {
        public static Resume initial(Profile profile) {
            return new Resume(0, 0, null, null, profile.name(), profile.kana(), profile.birthDate(),
                    profile.gender(), profile.postalCode(), profile.address(), profile.addressKana(),
                    profile.phone(), profile.contactEmail(), null, null, null, List.of());
        }
    }
    public record Entry(long id, long version, String kind, Integer year, Integer month,
            String content, boolean remove) { }
}
