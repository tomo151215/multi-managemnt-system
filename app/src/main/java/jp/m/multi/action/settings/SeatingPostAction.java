package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public final class SeatingPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    private static String field(HttpServletRequest request,String key) {
        String value=Web.singleParameter(request,key);
        if (value==null) throw new IllegalArgumentException("入力項目が重複または不足しています。");
        return value;
    }

    @Override public void execute(HttpServletRequest request,HttpServletResponse response) throws IOException,SQLException {
        var session=request.getSession();
        var service=AppContext.from(request.getServletContext()).getSeatingService();
        var actor=Web.getLoginUser(request);
        int year=0;
        long plan=0;
        LocalDate start=null;
        try {
            year=Integer.parseInt(field(request,"year"));
            plan=Long.parseLong(field(request,"plan"));
            long version=Long.parseLong(field(request,"version"));
            start=LocalDate.parse(field(request,"start"));
            String operation=field(request,"operation");
            if ("layout".equals(operation)) {
                if (plan==0) {
                    synchronized (session) {
                        if (!field(request,"newPlanToken").equals(session.getAttribute("newPlanToken"))) {
                            throw new IllegalArgumentException("発行済みの画面です。座席表を確認してください。");
                        }
                        session.removeAttribute("newPlanToken");
                    }
                }
                plan=service.addLayout(actor,year,plan,version,Web.singleParameter(request,"scope"),
                        plan==0 ? Long.parseLong(field(request,"room")) : 0,Web.singleParameter(request,"name"),
                        start,Integer.parseInt(field(request,"rows")),Integer.parseInt(field(request,"cols")),
                        field(request,"disabled"));
            } else if ("assign".equals(operation)) {
                var desired=new HashMap<String,Long>();
                for (String key:request.getParameterMap().keySet()) {
                    if (!key.startsWith("seat-")) continue;
                    String value=field(request,key);
                    desired.put(key.substring(5),value.isEmpty() ? null : Long.valueOf(value));
                }
                service.change(actor,year,plan,version,Long.parseLong(field(request,"layout")),start,
                        LocalDate.parse(field(request,"end")),desired);
            } else throw new IllegalArgumentException("操作を選択してください。");
            session.setAttribute("seatingNotice","layout".equals(operation) ? "新しい座席表版を登録しました。" : "座席の割当を保存しました。");
        } catch (NumberFormatException | DateTimeParseException e) {
            session.setAttribute("seatingError","年度・期間・行数・列数・座席の指定を確認してください。");
        } catch (IllegalArgumentException e) {
            session.setAttribute("seatingError",e.getMessage());
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState())) {
                session.setAttribute("seatingError",e.getMessage());
            } else if ("23000".equals(e.getSQLState()) || "40001".equals(e.getSQLState())) {
                session.setAttribute("seatingError","他の割当や設定と競合しました。再表示して確認してください。");
            } else throw e;
        }
        String target="/app/settings/seating?tab=classroom";
        if (year>0) target+="&year="+year;
        if (plan>0) target+="&plan="+plan;
        if (start!=null) target+="&date="+start;
        Web.redirect(request,response,target);
    }
}
