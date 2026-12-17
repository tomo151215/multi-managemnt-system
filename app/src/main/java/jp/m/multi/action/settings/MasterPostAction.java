package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

/** UNIQUEのない教室名・資格名も、同じフォームの再送から重複登録しない。 */
public class MasterPostAction extends Action {
    private static final Set<String> TABS = Set.of("index","classroom","certificate","curriculum");

    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    static String issue(HttpServletRequest req,String tab) {
        if (!TABS.contains(tab)) return null;
        var session=req.getSession();
        var token=UUID.randomUUID().toString();
        synchronized (session) {
            String key="settings.create."+tab;
            @SuppressWarnings("unchecked")
            var pending=(LinkedHashSet<String>)session.getAttribute(key);
            if (pending==null) pending=new LinkedHashSet<>();
            if (pending.size()>=32) pending.removeFirst();
            pending.add(token);
            session.setAttribute(key,pending);
        }
        return token;
    }

    private boolean consume(HttpServletRequest req,String tab) {
        var session=req.getSession();
        synchronized(session) {
            return session.getAttribute("settings.create."+tab) instanceof Set<?> tokens
                    && tokens.remove(Web.singleParameter(req,"token"));
        }
    }

    private LocalDate date(HttpServletRequest request,String key) {
        String value=Web.singleParameter(request,key);
        if (value==null) throw new IllegalArgumentException("日付を指定してください。");
        return LocalDate.parse(value);
    }

    private long number(HttpServletRequest req,String key) {
        return req.getParameterValues(key)==null ? 0 : Long.parseLong(Web.singleParameter(req,key));
    }

    @Override public void execute(HttpServletRequest req, HttpServletResponse res)
            throws IOException,ServletException,SQLException {
        var actor=Web.getLoginUser(req);
        var service=AppContext.from(req.getServletContext()).getSettingsService();
        String tab=Web.singleParameter(req,"tab");
        if (tab==null || !TABS.contains(tab)) {
            Web.error(req,res,400,"登録する項目を選択してください。");
            return;
        }
        try {
            if (!consume(req,tab)) throw new IllegalArgumentException("このフォームは使用済みです。一覧を確認してください。");
            String notice="登録しました。";
            if ("index".equals(tab)) {
                int year=Integer.parseInt(Web.singleParameter(req,"year"));
                service.newYear(actor,year,date(req,"first"),date(req,"mid"),date(req,"next"),date(req,"last"));
                req.getSession().setAttribute("registeredYear",year);
                notice=year+"年度の前後期と年間カレンダーを登録しました。土日と日本の祝休日を反映しました。";
            } else if ("curriculum".equals(tab) && "homeroom".equals(Web.singleParameter(req,"kind"))) {
                service.homeroom(actor,number(req,"parent"),number(req,"target"),date(req,"start"),
                        Long.parseLong(Web.singleParameter(req,"version")),"yes".equals(Web.singleParameter(req,"replace")));
            } else if ("curriculum".equals(tab)) {
                service.academic(actor,Web.singleParameter(req,"kind"),Web.singleParameter(req,"name"),
                        number(req,"parent"),number(req,"target"),Math.toIntExact(number(req,"grade")),Web.singleParameter(req,"category"));
            } else {
                service.register(actor,tab,Web.singleParameter(req,"name"),Web.singleParameter(req,"use"));
            }
            req.getSession().setAttribute("settingsNotice",notice);
        } catch (NumberFormatException | ArithmeticException | DateTimeParseException e) {
            req.getSession().setAttribute("settingsError","日付と数値の入力を確認してください。");
        } catch (IllegalArgumentException e) {
            req.getSession().setAttribute("settingsError",e.getMessage());
        }
        String year=Web.singleParameter(req,"setupYear");
        String context="curriculum".equals(tab) && year!=null && year.matches("[1-9][0-9]{3}") ? "&year="+year : "";
        Web.redirect(req,res,"/app/settings/index?tab="+tab+context);
    }
}
