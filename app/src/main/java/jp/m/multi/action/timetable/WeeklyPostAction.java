package jp.m.multi.action.timetable;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.Arrays;
import java.util.List;
import jakarta.servlet.http.*;
import jp.m.multi.action.*;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.WeeklyPage.Edit;
import jp.m.multi.dto.timetable.WeeklyPage.Review;
import jp.m.multi.service.timetable.WeeklyService;
import jp.m.multi.util.Web;
import static jp.m.multi.action.timetable.WeeklyGetAction.value;

public class WeeklyPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    private LocalDate date(HttpServletRequest req,String name) {
        String v=Web.singleParameter(req,name);
        return v==null?null:LocalDate.parse(v);
    }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,SQLException {
        long term=0,template=0;
        boolean period="period".equals(Web.singleParameter(req,"operation"));
        String errorKey=period?"settingsError":"weeklyError";
        try {
            if(period) {
                AppContext.from(req.getServletContext()).getWeeklyService().period(Web.getLoginUser(req),
                        Integer.parseInt(Web.singleParameter(req,"number")),Web.singleParameter(req,"name"),
                        Web.singleParameter(req,"from"),Web.singleParameter(req,"until"),date(req,"start"));
                req.getSession().setAttribute("settingsNotice","時限の適用開始日を登録しました。");
                Web.redirect(req,res,"/app/settings/index?tab=timetable");
                return;
            }
            term=value(req,"term");
            template=value(req,"template");
            var service=AppContext.from(req.getServletContext()).getWeeklyService();
            String operation=Web.singleParameter(req,"operation");
            if ("confirm".equals(operation)) {
                if (!(req.getSession().getAttribute("weeklyReview") instanceof Review review)
                        || review.edit().term()!=term || review.edit().template()!=template
                        || !review.revision().equals(Web.singleParameter(req,"revision")))
                    throw new IllegalArgumentException("確認した内容が見つかりません。変更内容を再確認してください。");
                req.getSession().removeAttribute("weeklyReview");
                template=service.confirm(Web.getLoginUser(req),review);
                req.getSession().setAttribute("weeklyNotice","週時間割を更新しました。授業 "+review.newLessons()
                        +" 件と名簿の延べ "+review.newPeople()+" 人分を作成しました。");
                Web.redirect(req,res,"/app/timetable/weekly?term="+term+"&template="+template);
                return;
            }
            String[] days=req.getParameterValues("holiday");
            if(Web.singleParameter(req,"version")==null) throw new NumberFormatException();
            Edit edit=new Edit(term,template,value(req,"version"),Web.singleParameter(req,"operation"),
                    date(req,"start"),date(req,"end"),Math.toIntExact(value(req,"day")),value(req,"period"),
                    value(req,"offering"),value(req,"staff"),value(req,"room"),value(req,"layout")==0?null:value(req,"layout"),
                    value(req,"remove"),days==null?List.of():Arrays.stream(days).map(LocalDate::parse).toList());
            if(WeeklyService.needsReview(operation)) {
                var review=service.preview(Web.getLoginUser(req),edit);
                req.getSession().setAttribute("weeklyReview",review);
                Web.redirect(req,res,"/app/timetable/weekly?term="+term+"&template="+template+"&review=1");
                return;
            }
            template=service.save(Web.getLoginUser(req),edit);
            req.getSession().setAttribute("weeklyNotice","週時間割の設定を保存しました。");
        } catch(NumberFormatException | DateTimeException | ArithmeticException ex) {
            req.getSession().setAttribute(errorKey,"選択した項目と日付を確認してください。");
        } catch(IllegalArgumentException ex) {
            req.getSession().setAttribute(errorKey,ex.getMessage());
        }
        Web.redirect(req,res,period?"/app/settings/index?tab=timetable":"/app/timetable/weekly?term="+term+"&template="+template);
    }
}
