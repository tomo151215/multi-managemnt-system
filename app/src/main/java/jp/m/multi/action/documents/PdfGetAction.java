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

public class PdfGetAction extends DocumentAction {
    @Override
    void handle(HttpServletRequest request, HttpServletResponse response,
            DocumentService service, LoginUserDto actor, long student) throws IOException, SQLException, ServletException {
        Long id = optionalId(request, "resume");
        if (id == null) throw new IllegalArgumentException("履歴書を指定してください。");
        var page = service.load(actor, student, id, null, null);
        if (!Long.toString(page.resume().version()).equals(Web.singleParameter(request,"version"))
                || !page.today().toString().equals(Web.singleParameter(request,"date"))) {
            Web.redirectPage(request,response,"/app/documents/index?student=" + student + "&resume=" + id + "&preview=1");
            return;
        }
        byte[] pdf;
        try {
            ResumePdf.validate(page);
            byte[] image = ResumePhotos.read(page.photo(), request.getServletContext()::getResourceAsStream);
            pdf = ResumePdf.render(page, image);
        } catch (IllegalArgumentException | IllegalStateException e) {
            request.setAttribute("resumeError", e.getMessage());
            render(request, response, page);
            return;
        }
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"resume-" + id + ".pdf\"");
        response.setHeader("Cache-Control", "private, no-store");
        response.setContentLength(pdf.length);
        response.getOutputStream().write(pdf);
    }
}
