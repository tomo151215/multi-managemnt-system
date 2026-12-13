package jp.m.multi.action.documents;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.util.Web;

public class IndexGetAction extends DocumentAction {
    @Override
    void handle(HttpServletRequest request, HttpServletResponse response,
            DocumentService service, LoginUserDto actor, long student) throws ServletException, IOException, SQLException {
        Long resumeId = "new".equals(Web.singleParameter(request, "resume")) ? Long.valueOf(0) : optionalId(request, "resume");
        var page = service.load(actor, student, resumeId, Web.singleParameter(request, "q"), Web.singleParameter(request, "sort"));
        if (Long.valueOf(student).equals(request.getSession().getAttribute("savedResumeOwner"))) {
            request.setAttribute("resumeSaved", true);
            request.getSession().removeAttribute("savedResumeOwner");
        }
        render(request, response, page);
    }
}
