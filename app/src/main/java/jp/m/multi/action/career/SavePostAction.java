package jp.m.multi.action.career;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeParseException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.career.CareerForm;
import jp.m.multi.util.Web;

public final class SavePostAction extends Action {
    @Override public void execute(HttpServletRequest req,HttpServletResponse res)
            throws IOException, ServletException, SQLException {
        var actor=Web.getLoginUser(req);
        String base=actor.getAccountType()==AccountType.STAFF ? "/app/career/overview" : "/app/career/applications";
        var form=new CareerForm(req.getParameterMap());
        String problem=null;
        try {
            var operation=form.value("operation","");
            if (operation.equals("company") || operation.equals("office")) {
                if (actor.getAccountType()!=AccountType.STAFF) throw new SecurityException();
                long company=form.number("company");
                base+="?tab=overview&master=1&company="+company;
                if (form.number(operation)==0) CreateToken.consume(req,operation,company);
            } else if (!operation.equals("create")) {
                base+="?tab=overview&application="+form.number("application");
            }
            long application=AppContext.from(req.getServletContext()).getCareerService().save(actor,form);
            if (operation.equals("create")) base+="?application="+application;
            req.getSession().setAttribute("careerNotice","保存しました。");
        } catch (SecurityException e) {
            Web.error(req,res,403,"この操作を行う権限がありません。");
            return;
        } catch (NumberFormatException | DateTimeParseException e) {
            problem="日時と番号を確認してください。";
        } catch (IllegalArgumentException e) {
            problem=e.getMessage();
        } catch (SQLException e) {
            String reason = switch (e.getErrorCode()) {
                case 1062 -> "同じ表示順または登録済みのリクエストです。一覧を確認してください。";
                case 1216,1217,1451,1452,3819 -> "対象や選考結果に矛盾があります。入力内容を確認してください。";
                case 1213,1205 -> "同時に変更されました。最新の内容を確認してください。";
                case 1644 -> "在籍・進捗、開校時間、選考日時と前後5分の空きを確認してください。変更は保存されていません。";
                default -> throw e;
            };
            problem=reason;
        }
        if (problem!=null) {
            if ("true".equalsIgnoreCase(req.getHeader("HX-Request")) && "step".equals(req.getParameter("operation"))) {
                res.setStatus(422);
                res.setContentType("text/plain;charset=UTF-8");
                res.getWriter().write(problem);
                return;
            }
            req.getSession().setAttribute("careerError",problem);
        }
        Web.redirectPage(req,res,base);
    }
}
