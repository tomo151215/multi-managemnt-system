package jp.m.multi.action.timetable;

import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.CalendarPlan;
import jp.m.multi.dto.timetable.CalendarPlan.Change;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class CalendarPostAction extends Action {
    private record Review(UUID token, long account, CalendarPlan plan) { }
    private static final String KEY = CalendarPostAction.class.getName();

    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        var actor = Web.getLoginUser(request);
        var service = AppContext.from(request.getServletContext()).getTimetableService();
        HttpSession session = request.getSession();
        String scope = "all".equals(value(request, "scope")) ? "all" : "mine";
        String target = "/app/timetable/index?tab=month&scope=" + scope;
        try {
            if (request.getParameterMap().values().stream().anyMatch(values -> values.length!=1))
                throw new IllegalArgumentException("同じ入力項目が重複しています。");
            switch (value(request,"operation")) {
                case "review" -> {
                    LocalDate date = LocalDate.parse(value(request,"first"));
                    String end = value(request,"last");
                    Change change = new Change(date,end.isEmpty() ? date : LocalDate.parse(end),
                            value(request,"kind"),value(request,"itemKind"),value(request,"name"));
                    target += "&date=" + date;
                    var plan = service.review(actor,change);
                    var review = new Review(UUID.randomUUID(),actor.getAccountId(),plan);
                    session.setAttribute(KEY,review);
                    request.setAttribute("reviewToken", review.token());
                    request.setAttribute("calendarScope", scope);
                    request.setAttribute("plan",plan);
                    PageView.render(request,response,"学校日程の変更確認","timetable","timetable/review");
                    return;
                }
                case "confirm" -> {
                    Review review;
                    synchronized (session) {
                        review = (Review)session.getAttribute(KEY);
                        if (review==null || review.account()!=actor.getAccountId()
                                || !review.token().toString().equals(value(request,"token"))) {
                            throw new IllegalArgumentException("確認画面の有効期限が切れています。対象期間を選び直してください。");
                        }
                        session.removeAttribute(KEY);
                    }
                    target += "&date=" + review.plan().change().first();
                    service.saveCalendar(actor,review.plan());
                    session.setAttribute("calendarNotice","学校日程を保存しました。");
                }
                case "edit" -> {
                    LocalDate date = LocalDate.parse(value(request,"first"));
                    target += "&date=" + date;
                    service.editItem(actor,Long.parseLong(value(request,"item")),Long.parseLong(value(request,"version")),
                            date,value(request,"itemKind"),value(request,"name"));
                    session.setAttribute("calendarNotice","カレンダー予定を更新しました。");
                }
                default -> throw new IllegalArgumentException("変更操作を選択してください。");
            }
        } catch (DateTimeException | NumberFormatException e) {
            session.setAttribute("calendarError","日付と対象の予定を確認してください。");
        } catch (IllegalArgumentException e) {
            session.setAttribute("calendarError",e.getMessage());
        } catch (SQLException e) {
            if (e.getErrorCode()!=1205 && (e.getSQLState()==null || !Set.of("45000","23000","40001").contains(e.getSQLState()))) throw e;
            session.setAttribute("calendarError","学校日程を保存できませんでした。授業・出欠・予約の状態を再確認してください。");
        }
        Web.redirect(request,response,target);
    }

    private static String value(HttpServletRequest request,String name) {
        String value = request.getParameter(name);
        return value==null ? "" : value;
    }
}
