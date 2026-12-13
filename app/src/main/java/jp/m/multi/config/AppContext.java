package jp.m.multi.config;

import jakarta.servlet.ServletContext;
import jp.m.multi.service.academic.StudentInfoService;
import jp.m.multi.service.academic.EnrollmentService;
import jp.m.multi.service.settings.SeatingService;
import jp.m.multi.service.timetable.DayChangeService;
import jp.m.multi.service.timetable.WeeklyService;
import jp.m.multi.service.auth.AuthService;
import jp.m.multi.service.timetable.TimetableService;
import jp.m.multi.service.settings.AccountAdminService;
import jp.m.multi.service.settings.SettingsService;
import jp.m.multi.service.settings.MasterEditService;
import jp.m.multi.service.settings.AcademicPlanService;
import jp.m.multi.service.academic.RecordRemovalService;
import jp.m.multi.service.grades.GradeService;
import jp.m.multi.service.attendance.AttendanceService;
import jp.m.multi.service.career.CareerService;
import jp.m.multi.service.career.BookingService;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.service.weather.WeatherService;

/** 全利用者が共有するServiceと設定を保持 */
public class AppContext {
    public static final String KEY = AppContext.class.getName();
    private final AuthService authService;
    private final StudentInfoService studentInfoService;
    private final WeatherService weatherService;
    private final TimetableService timetableService;
    private final AccountAdminService accountAdminService;
    private final SettingsService settingsService;
    private final GradeService gradeService;
    private final AttendanceService attendanceService;
    private final CareerService careerService;
    private final BookingService bookingService;
    private final DocumentService documentService;
    private final EnrollmentService enrollmentService;
    private final SeatingService seatingService;
    private final DayChangeService dayChangeService;
    private final WeeklyService weeklyService;
    private final MasterEditService masterEditService;
    private final AcademicPlanService academicPlanService;
    private final RecordRemovalService recordRemovalService;
    private final int sessionTimeout;

    public AppContext(AuthService authService, StudentInfoService studentInfoService,
            WeatherService weatherService, int sessionTimeout, TimetableService timetableService,
            AccountAdminService accountAdminService, SettingsService settingsService,
            GradeService gradeService, AttendanceService attendanceService, CareerService careerService,
            BookingService bookingService, DocumentService documentService,
            EnrollmentService enrollmentService, SeatingService seatingService,
            DayChangeService dayChangeService, WeeklyService weeklyService, MasterEditService masterEditService,
            AcademicPlanService academicPlanService, RecordRemovalService recordRemovalService) {
        this.authService = authService;
        this.studentInfoService = studentInfoService;
        this.weatherService = weatherService;
        this.sessionTimeout = sessionTimeout;
        this.timetableService = timetableService;
        this.accountAdminService = accountAdminService;
        this.settingsService = settingsService;
        this.gradeService = gradeService;
        this.attendanceService = attendanceService;
        this.careerService = careerService;
        this.bookingService = bookingService;
        this.documentService = documentService;
        this.enrollmentService = enrollmentService;
        this.seatingService = seatingService;
        this.dayChangeService = dayChangeService;
        this.weeklyService = weeklyService;
        this.masterEditService = masterEditService;
        this.academicPlanService = academicPlanService;
        this.recordRemovalService = recordRemovalService;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public StudentInfoService getStudentInfoService() {
        return studentInfoService;
    }

    public WeatherService getWeatherService() {
        return weatherService;
    }

    public TimetableService getTimetableService() {
        return timetableService;
    }

    public SettingsService getSettingsService() {
        return settingsService;
    }

    public GradeService getGradeService() { return gradeService; }

    public AttendanceService getAttendanceService() { return attendanceService; }

    public CareerService getCareerService() { return careerService; }

    public BookingService getBookingService() { return bookingService; }

    public DocumentService getDocumentService() { return documentService; }

    public EnrollmentService getEnrollmentService() { return enrollmentService; }
    public SeatingService getSeatingService() { return seatingService; }
    public DayChangeService getDayChangeService() { return dayChangeService; }
    public WeeklyService getWeeklyService() { return weeklyService; }
    public MasterEditService getMasterEditService() { return masterEditService; }
    public AcademicPlanService getAcademicPlanService() { return academicPlanService; }
    public RecordRemovalService getRecordRemovalService() { return recordRemovalService; }

    public AccountAdminService getAccountAdminService() {
        return accountAdminService;
    }

    public int getSessionTimeout() {
        return sessionTimeout;
    }

    public static AppContext from(ServletContext context) {
        return (AppContext) context.getAttribute(KEY);
    }
}
