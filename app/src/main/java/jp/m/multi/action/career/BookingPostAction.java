package jp.m.multi.action.career;

import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.util.Web;

public class BookingPostAction extends Action {
    private static final Set<String> FIELDS = Set.of("csrfToken", "operation", "selection", "version", "day",
            "room", "start", "end", "from", "until", "confirm");

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        var actor = Web.getLoginUser(request);
        String target = actor.getAccountType()==AccountType.STAFF
                ? "/app/career/overview?tab=teacher-reservation" : "/app/career/applications?tab=reservations";
        var session = request.getSession();
        try {
            if (!FIELDS.containsAll(request.getParameterMap().keySet())
                    || request.getParameterMap().values().stream().anyMatch(values -> values.length!=1)) {
                throw new IllegalArgumentException("予約フォームの入力項目を確認してください。");
            }
            var service = AppContext.from(request.getServletContext()).getBookingService();
            long selection = Long.parseLong(request.getParameter("selection"));
            long version = Long.parseLong(request.getParameter("version"));
            LocalDate day = LocalDate.parse(required(request,"day"));
            if (selection<1 || version<0 || day.isBefore(LocalDate.of(1000,4,1)) || day.isAfter(LocalDate.of(9999,3,31)))
                throw new IllegalArgumentException("対象日と選考を確認してください。");
            target += "&date=" + day + "&selection=" + selection;
            if (!"1".equals(request.getParameter("confirm"))) {
                throw new IllegalArgumentException("予約の内容を確認してください。");
            }
            switch (required(request, "operation")) {
                case "book" -> {
                    Long room = Long.valueOf(required(request,"room"));
                    service.replace(actor,selection,version,room,day,
                            LocalTime.parse(required(request,"start")),LocalTime.parse(required(request,"end")),
                            optionalDateTime(request,"from"),optionalDateTime(request,"until"));
                    target += "&room=" + room;
                    session.setAttribute("careerNotice","会場予約を保存しました。");
                }
                case "cancel" -> {
                    service.replace(actor,selection,version,null,null,null,null,null,null);
                    session.setAttribute("careerNotice","会場予約を取り消しました。");
                }
                default -> throw new IllegalArgumentException("予約操作を確認してください。");
            }
        } catch (NumberFormatException | DateTimeException e) {
            session.setAttribute("careerError","対象の選考、会場、予約日時を確認してください。");
        } catch (IllegalArgumentException e) {
            session.setAttribute("careerError",e.getMessage());
        } catch (SecurityException e) {
            session.setAttribute("careerError","現在操作できる選考と予約を選択してください。");
        }
        Web.redirectPage(request,response,target);
    }

    private static String required(HttpServletRequest request,String name) {
        String value = request.getParameter(name);
        if (value==null || value.isBlank()) throw new IllegalArgumentException("対象の選考、会場、予約日時を入力してください。");
        return value;
    }

    private static LocalDateTime optionalDateTime(HttpServletRequest request,String name) {
        String value = request.getParameter(name);
        return value==null || value.isBlank() ? null : LocalDateTime.parse(value);
    }
}
