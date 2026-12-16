package jp.m.multi.action.settings;

import java.io.IOException;
import java.io.Serializable;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.SeatingPage;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class SeatingGetAction extends Action {
    private static final String PENDING = SeatingGetAction.class.getName() + ".pending";

    record Target(int year, long plan, long version, long layout, LocalDate date) implements Serializable {
        static Target from(SeatingPage page) {
            return new Target(page.year(), page.plan() == null ? 0 : page.plan().id(),
                    page.plan() == null ? 0 : page.plan().version(),
                    page.layout() == null ? 0 : page.layout().id(), page.date());
        }
    }

    // 表示条件をタブごとに保存する。同じ版の別の日を表示した場合も元の画面を上書きしない。
    static String issue(HttpSession session, Target target) {
        String token = UUID.randomUUID().toString();
        synchronized (session) {
            @SuppressWarnings("unchecked")
            var pending = (LinkedHashMap<String,Target>)session.getAttribute(PENDING);
            if (pending == null) pending = new LinkedHashMap<>();
            if (pending.size() >= 32) pending.pollFirstEntry();
            pending.put(token,target);
            session.setAttribute(PENDING,pending);
        }
        return token;
    }

    static void consume(HttpSession session, String token, int year, long plan, long version, long layout, LocalDate day) {
        synchronized (session) {
            if (session.getAttribute(PENDING) instanceof LinkedHashMap<?,?> pending
                    && pending.remove(token) instanceof Target target
                    && target.year() == year && target.plan() == plan && target.version() == version
                    && (day == null || layout > 0 && target.layout() == layout && day.equals(target.date()))) return;
        }
        throw new IllegalArgumentException("年度・座席表・表示日を再表示してから保存してください。");
    }

    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest request,HttpServletResponse response)
            throws IOException,ServletException,SQLException {
        try {
            if (request.getParameterMap().values().stream().anyMatch(values -> values.length != 1)) {
                throw new IllegalArgumentException("年度・座席表・日付を一つずつ指定してください。");
            }
            String year=Web.singleParameter(request,"year");
            String plan=Web.singleParameter(request,"plan");
            String date=Web.singleParameter(request,"date");
            var service=AppContext.from(request.getServletContext()).getSeatingService();
            var page=service.load(Web.getLoginUser(request),year==null ? null : Integer.valueOf(year),
                    plan==null || plan.isBlank() ? null : Long.valueOf(plan),date==null ? null : LocalDate.parse(date));
            request.setAttribute("seating",page);
            var session=request.getSession();
            request.setAttribute("planToken",issue(session,Target.from(page)));
            for (String key:List.of("seatingError","seatingNotice")) {
                request.setAttribute(key,session.getAttribute(key));
                session.removeAttribute(key);
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            Web.error(request,response,400,"年度・座席表・日付を確認してください。");
            return;
        } catch (IllegalArgumentException e) {
            Web.error(request,response,400,e.getMessage());
            return;
        }
        PageView.render(request,response,"座席表の管理","settings","settings/seating");
    }
}
