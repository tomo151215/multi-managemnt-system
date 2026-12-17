package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public class PeriodPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,SQLException {
        var actor=Web.getLoginUser(req);
        try {
            CreateToken.consume(req,"settings-period",actor.getAccountId());
            String start=Web.singleParameter(req,"start");
            AppContext.from(req.getServletContext()).getWeeklyService().period(actor,
                    Integer.parseInt(Web.singleParameter(req,"number")),Web.singleParameter(req,"name"),
                    Web.singleParameter(req,"from"),Web.singleParameter(req,"until"),start==null?null:LocalDate.parse(start));
            req.getSession().setAttribute("settingsNotice","時限の適用開始日を登録しました。");
        } catch (NumberFormatException | DateTimeParseException e) {
            req.getSession().setAttribute("settingsError","日付と数値の入力を確認してください。");
        } catch (IllegalArgumentException e) {
            req.getSession().setAttribute("settingsError",e.getMessage());
        }
        Web.redirect(req,res,"/app/settings/index?tab=timetable");
    }
}
