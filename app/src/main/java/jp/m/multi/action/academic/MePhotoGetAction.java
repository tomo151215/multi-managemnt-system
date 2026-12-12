package jp.m.multi.action.academic;

import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

/** WEB-INF 内の顔写真は、認証された本人のDBに登録された相対キーでのみ配信する。 */
public final class MePhotoGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STUDENT_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        if (!request.getParameterMap().isEmpty()) {
            response.sendError(400);
            return;
        }
        var context = request.getServletContext();
        String key = AppContext.from(context).getStudentInfoService().photoKey(Web.getLoginUser(request));
        if (key == null || !key.matches("(?:[a-zA-Z0-9_-]+/)*[a-zA-Z0-9_-]+\\.jpg")) {
            response.sendError(404);
            return;
        }
        try (InputStream photo = context.getResourceAsStream("/WEB-INF/student-photos/" + key)) {
            if (photo == null) {
                response.sendError(404);
                return;
            }
            response.setContentType("image/jpeg");
            response.setHeader("Cache-Control", "private, no-store");
            photo.transferTo(response.getOutputStream());
        }
    }
}
