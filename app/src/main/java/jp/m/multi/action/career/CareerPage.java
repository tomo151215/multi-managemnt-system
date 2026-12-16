package jp.m.multi.action.career;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.career.Career.Filter;
import jp.m.multi.dto.career.CareerForm;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

final class CareerPage {
    private CareerPage() { }

    static void show(HttpServletRequest req, HttpServletResponse res)
            throws SQLException, ServletException, IOException {
        var actor=Web.getLoginUser(req);
        boolean staff=actor.getAccountType()==AccountType.STAFF;
        var context=AppContext.from(req.getServletContext());
        var service=context.getCareerService();
        var f=new CareerForm(req.getParameterMap());
        try {
            if (!staff && req.getParameterValues("student")!=null) throw new SecurityException();
            String tab=f.value("tab","overview");
            boolean master="companies".equals(tab) || "1".equals(f.value("master",""));
            if(master) tab="overview";
            String search=f.value("q","");
            if (tab.equals("documents") && !staff) {
                Web.redirect(req,res,"/app/documents/index");
                return;
            }
            req.setAttribute("staffView",staff);
            req.setAttribute("careerTab",tab);
            req.setAttribute("activeTab",staff ? tab : "overview");
            if (tab.equals("overview")) {

                req.setAttribute("masterOpen",master);
                req.setAttribute("requestToken",UUID.randomUUID().toString());
                var filters = new Filter(search, f.value("state",""),f.value("kind",""),f.value("result",""),
                        f.value("cohort","course"),f.value("sort","number"),Long.parseLong(f.value("student","0")),
                        Long.parseLong(f.value("application","0")),Integer.parseInt(f.value("page","1")),
                        "mine".equals(f.value("scope","all")));
                req.setAttribute("filters",filters);
                var overview=service.load(actor,filters);
                req.setAttribute("overview",overview);
                if (overview.detail()==null) {
                    var companies=service.companies(actor,Long.parseLong(f.value("company","0")),
                            master ? f.value("companySearch","") : "");
                    req.setAttribute("master",companies);
                    if (staff) {
                        if (companies.selected()==null) CreateToken.issue(req,"company",0);
                        else CreateToken.issue(req,"office",companies.selected().id());
                    }
                }
                if(staff && overview.detail()==null) {
                    String applications=f.value("maxApplications","");
                    String offers=f.value("maxOffers","");
                    var candidates=overview.students().stream()
                            .filter(s -> filters.includes(s,actor.getProfileId())).toList();
                    req.setAttribute("candidates",candidates);
                    var support=service.support(overview.students(),filters.cohort(),
                            applications.isEmpty()?Integer.MAX_VALUE:Integer.parseInt(applications),
                            offers.isEmpty()?Integer.MAX_VALUE:Integer.parseInt(offers),
                            "1".equals(f.value("attention","")));
                    req.setAttribute("support",support.stream()
                            .filter(s -> filters.includes(s.counts(),actor.getProfileId())).toList());
                }
            } else if (tab.equals(staff ? "teacher-reservation" : "reservations")) {
                String date=f.value("date","");
                var rooms=context.getBookingService().load(actor,date.isEmpty() ? null : LocalDate.parse(date),search);
                req.setAttribute("rooms",rooms);
                req.setAttribute("bookingWeek",context.getBookingService().week(actor,rooms.day(),Long.parseLong(f.value("room","0"))));
                long selection=Long.parseLong(f.value("selection","0"));
                if (selection<0 || (selection==0 && req.getParameter("selection")!=null)) throw new NumberFormatException();
                req.setAttribute("bookingSelection",selection);
            } else {
                throw new IllegalArgumentException();
            }
        } catch (SecurityException e) {
            Web.error(req,res,403,"この応募を閲覧する権限がありません。");
            return;
        } catch (IllegalArgumentException | DateTimeParseException e) {
            Web.error(req,res,400,"就職活動の表示条件を確認してください。");
            return;
        }
        for (String key : Set.of("careerNotice","careerError")) {
            req.setAttribute(key, req.getSession().getAttribute(key));
            req.getSession().removeAttribute(key);
        }
        PageView.render(req,res,"就職活動","career",staff ? "career/overview" : "career/applications");
    }
}
