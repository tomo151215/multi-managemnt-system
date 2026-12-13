package jp.m.multi.listener;

import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.SessionCookieConfig;
import java.time.Clock;
import java.time.ZoneId;
import jp.m.multi.config.AppConfig;
import jp.m.multi.config.AppContext;
import jp.m.multi.config.DataSourceFactory;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jp.m.multi.security.BcryptPasswordHasher;
import jp.m.multi.dao.auth.JdbcAccountDao;
import jp.m.multi.dao.academic.JdbcStudentInfoDao;
import jp.m.multi.dao.academic.JdbcStudentGradeDao;
import jp.m.multi.dao.academic.JdbcStudentAttendanceDao;
import jp.m.multi.dao.weather.JdbcWeatherCacheDao;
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
import jp.m.multi.service.weather.MiyazakiWeatherClient;
import jp.m.multi.service.weather.WeatherService;
import jp.m.multi.service.weather.WeatherScheduler;

public final class AppInitializer implements ServletContextListener {
    private HikariDataSource dataSource;
    private WeatherScheduler scheduler;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        AppConfig config = AppConfig.load();
        SessionCookieConfig cookie = event.getServletContext().getSessionCookieConfig();
        cookie.setHttpOnly(true);
        cookie.setSecure(config.isSecureCookie());
        cookie.setAttribute("SameSite", "Lax");
        dataSource = DataSourceFactory.create(config);
        var hasher = new BcryptPasswordHasher();
        AuthService auth = new AuthService(dataSource, new JdbcAccountDao(), hasher);
        Clock clock = Clock.system(ZoneId.of("Asia/Tokyo"));
        StudentInfoService studentInfo = new StudentInfoService(dataSource, new JdbcStudentInfoDao(),
                new JdbcStudentAttendanceDao(), new JdbcStudentGradeDao(), clock);
        WeatherService weather = new WeatherService(new JdbcWeatherCacheDao(dataSource),
                new MiyazakiWeatherClient(), clock);
        scheduler = new WeatherScheduler(weather, clock);
        event.getServletContext().setAttribute(AppContext.KEY,
                new AppContext(auth, studentInfo, weather, config.getSessionTimeout(),
                        new TimetableService(dataSource, clock), new AccountAdminService(dataSource, hasher),
                        new SettingsService(dataSource), new GradeService(dataSource, clock),
                        new AttendanceService(dataSource, clock), new CareerService(dataSource),
                        new BookingService(dataSource, clock), new DocumentService(dataSource, clock),
                        new EnrollmentService(dataSource, clock), new SeatingService(dataSource, clock),
                        new DayChangeService(dataSource, clock), new WeeklyService(dataSource, clock),
                        new MasterEditService(dataSource), new AcademicPlanService(dataSource, clock),
                        new RecordRemovalService(dataSource, clock)));
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        try {
            if (scheduler != null) scheduler.close();
            // アプリが管理しているDB接続プールを閉じる
            if (dataSource != null) {
                dataSource.close();
            }
        } finally {
            // MySQLドライバーの後処理用スレッドを停止する
            AbandonedConnectionCleanupThread.checkedShutdown();

            // アプリ全体で共有していた情報を取り除く
            event.getServletContext().removeAttribute(AppContext.KEY);
        }
    }
}
