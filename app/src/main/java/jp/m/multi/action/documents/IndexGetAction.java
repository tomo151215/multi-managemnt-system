package jp.m.multi.action.documents;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.service.documents.ResumePdf;
import jp.m.multi.service.documents.ResumePhotos;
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
        if (resumeId != null && resumeId > 0 && "1".equals(Web.singleParameter(request, "preview"))) {
            try {
                ResumePdf.validate(page);
                var image = ResumePhotos.read(page.photo(), request.getServletContext()::getResourceAsStream);
                request.setAttribute("previewImage", ResumePdf.preview(ResumePdf.render(page, image)));
                request.setAttribute("previewReady", true);
                ResumePreview.of(page).remember(request);
            } catch (IllegalArgumentException | IllegalStateException e) {
                request.setAttribute("resumeError", e.getMessage());
            }
        }
        render(request, response, page);
    }
}
