package jp.m.multi.action.documents;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.documents.DocumentPage.Application;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.util.Web;

public class CertificatePostAction extends DocumentAction {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STUDENT_ONLY; }

    @Override
    void handle(HttpServletRequest request, HttpServletResponse response,
            DocumentService service, LoginUserDto actor, long student) throws ServletException, IOException, SQLException {
        var page = service.load(actor, student, null, null, null);
        if (DocumentService.blockedReason(page) != null) {
            request.setAttribute("certificateBlocked",true);
        } else if (!"edit".equals(Web.singleParameter(request, "mode"))) {
            var form = new Application(Web.singleParameter(request, "kind"), Web.singleParameter(request, "company"),
                    Web.singleParameter(request, "copies"), Web.singleParameter(request, "neededOn"),
                    Web.singleParameter(request, "purpose"));
            try {
                request.setAttribute("certificateMail", DocumentService.confirm(actor, page, form));
            } catch (IllegalArgumentException error) {
                request.setAttribute("certificateError", error.getMessage());
            }
        }
        render(request, response, page);
    }
}
