package jp.m.multi.action.timetable;

import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.DayChangePage.Edit;
import jp.m.multi.util.Web;

public class ChangePostAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request,HttpServletResponse response) throws SQLException {
        String target="/app/timetable/change";
        try {
            if (!Set.of("csrfToken","date","curriculum","slot","revision","display","content","event","eventName","action")
                    .containsAll(request.getParameterMap().keySet())
                    || request.getParameterMap().values().stream().anyMatch(v -> v.length!=1))
                throw new IllegalArgumentException("日別変更の入力項目を確認してください。");
            LocalDate date=LocalDate.parse(value(request,"date"));
            long curriculum=Long.parseLong(value(request,"curriculum"));
            target+="?date="+date+"&curriculum="+curriculum;
            String display=display(value(request,"action"),value(request,"display"));
            var edit=new Edit(date,curriculum,value(request,"revision"),Integer.parseInt(value(request,"slot")),
                    display,Long.parseLong(value(request,"content")),Long.parseLong(value(request,"event")),
                    value(request,"eventName").strip());
            AppContext.from(request.getServletContext()).getDayChangeService().save(Web.getLoginUser(request),edit);
            request.getSession().setAttribute("changeNotice","日別変更を保存しました。");
        } catch (NumberFormatException | DateTimeException e) {
            request.getSession().setAttribute("changeError","日付と授業の配置を確認してください。");
        } catch (IllegalArgumentException e) {
            request.getSession().setAttribute("changeError",e.getMessage());
        }
        Web.redirect(request,response,target);
    }

    static String display(String action,String kind) {
        if ("CANCEL".equals(action) || "RESTORE".equals(action)) return action;
        if ("SAVE".equals(action) && Set.of("NORMAL","EXAM","EVENT").contains(kind)) return kind;
        throw new IllegalArgumentException("変更操作と授業区分を選択してください。");
    }

    private static String value(HttpServletRequest request,String key) {
        String value=request.getParameter(key);
        return value==null ? "" : value;
    }
}
