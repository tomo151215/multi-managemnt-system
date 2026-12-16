package jp.m.multi.action.documents;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.service.PhotoImage;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.service.documents.ResumePhotos;

public class PhotoGetAction extends DocumentAction {
    @Override
    void handle(HttpServletRequest request, HttpServletResponse response,
            DocumentService service, LoginUserDto actor, long student) throws IOException, SQLException {
        Long id = optionalId(request, "resume");
        if (id == null) throw new IllegalArgumentException("履歴書を指定してください。");
        var page = service.load(actor, student, id, null, null);
        byte[] image = ResumePhotos.read(page.photo(), request.getServletContext()::getResourceAsStream);
        PhotoImage.decode(image);
        response.setContentType(page.photo().mediaType());
        response.setHeader("Cache-Control", "private, no-store");
        response.getOutputStream().write(image);
    }
}
