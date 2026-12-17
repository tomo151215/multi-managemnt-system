package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.Setup.*;
import jp.m.multi.util.Web;

public class SetupPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    private static String value(HttpServletRequest req,String key) {
        String value=Web.singleParameter(req,key);
        if (value==null && req.getParameterValues(key)!=null)
            throw new IllegalArgumentException("設定の表示条件が重複しています。");
        return value==null?"":value;
    }

    private static long number(HttpServletRequest req,String key) {
        return Long.parseLong(value(req,key));
    }

    private static Set<Long> selected(HttpServletRequest req,String key) {
        Set<Long> ids=new LinkedHashSet<>();
        String[] values=req.getParameterValues(key);
        if (values!=null) for (String item:values) {
            if (!ids.add(Long.parseLong(item))) throw new IllegalArgumentException("設定の表示条件が重複しています。");
        }
        return ids;
    }

    static Request parse(HttpServletRequest req) {
        if (!"yes".equals(value(req,"confirmed"))) throw new IllegalArgumentException("登録内容を確認してください。");
        var dates=new Dates(Integer.parseInt(value(req,"year")),LocalDate.parse(value(req,"first")),
                LocalDate.parse(value(req,"mid")),LocalDate.parse(value(req,"next")),LocalDate.parse(value(req,"last")));
        var groups=new ArrayList<Selection>();
        for (long id:selected(req,"groupId"))
            groups.add(new Selection(id,value(req,"group."+id),number(req,"teacher."+id),selected(req,"program."+id)));
        Extra extra=null;
        if ("yes".equals(value(req,"extra"))) {
            long course=number(req,"course");
            extra=new Extra(value(req,"group"),number(req,"teacher"),Integer.parseInt(value(req,"grade")),
                    course,value(req,"newCourse"),course==0?number(req,"department"):0,value(req,"newDepartment"),
                    number(req,"subject"),value(req,"newSubject"),value(req,"terms"),value(req,"requirement"));
        }
        var periods=new ArrayList<NewPeriod>();
        for (long id:selected(req,"period")) {
            if (id<0 || id>6) throw new NumberFormatException();
            periods.add(new NewPeriod((int)id,value(req,"period."+id),value(req,"start."+id),value(req,"end."+id)));
        }
        return new Request(value(req,"revision"),value(req,"name"),value(req,"opens"),value(req,"closes"),
                dates,groups,extra,periods,value(req,"room"));
    }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,SQLException {
        var actor=Web.getLoginUser(req);
        String url="/app/settings/setup";
        try {
            CreateToken.consume(req,"setup-"+value(req,"revision"),actor.getAccountId());
            var form=parse(req);
            AppContext.from(req.getServletContext()).getSettingsService().setup().save(actor,form);
            url+="?year="+form.dates().year();
        } catch (DateTimeParseException | NumberFormatException e) {
            req.getSession().setAttribute("setupError","日付と数値の入力を確認してください。");
        } catch (IllegalArgumentException e) {
            req.getSession().setAttribute("setupError",e.getMessage());
        }
        Web.redirect(req,res,url);
    }
}
