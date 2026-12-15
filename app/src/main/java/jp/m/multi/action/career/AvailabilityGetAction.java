package jp.m.multi.action.career;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.Set;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.career.CareerForm;
import jp.m.multi.util.Web;

public final class AvailabilityGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STUDENT_ONLY; }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws SQLException,IOException,ServletException {
        res.setHeader("Cache-Control","private, no-store");
        var form=new CareerForm(req.getParameterMap());
        try {
            if (!Set.of("step","starts","ends").equals(req.getParameterMap().keySet())) throw new IllegalArgumentException();
            var choices=AppContext.from(req.getServletContext()).getBookingService().available(Web.getLoginUser(req),
                    form.number("step"),form.date("starts"),form.date("ends"));
            req.setAttribute("choices", choices);
            Web.view(req,res,"career/availability");
        } catch (SecurityException e) {
            res.setStatus(403);
        } catch (IllegalArgumentException | DateTimeException e) {
            res.setStatus(400);
        }
    }
}
