package jp.m.multi.action.documents;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.documents.DocumentPage;
import jp.m.multi.service.documents.DocumentService;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

abstract class DocumentAction extends Action {
    @Override
    public final void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            var service = AppContext.from(request.getServletContext()).getDocumentService();
            var actor = Web.getLoginUser(request);
            Long student = optionalId(request, "student");
            handle(request, response, service, actor, DocumentService.studentId(actor, student));
        } catch (SecurityException e) {
            Web.error(request, response, 403, "この生徒の文書は操作できません。");
        } catch (NoSuchElementException e) {
            Web.error(request, response, 404, "対象の生徒または履歴書が見つかりません。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        }
    }

    abstract void handle(HttpServletRequest request, HttpServletResponse response,
            DocumentService service, LoginUserDto actor, long student) throws ServletException, IOException, SQLException;

    static Long optionalId(HttpServletRequest request, String key) {
        if (request.getParameterValues(key) == null) return null;
        try {
            long id = Long.parseLong(Web.singleParameter(request, key));
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { }
        throw new IllegalArgumentException("対象を一覧から選び直してください。");
    }

    static void render(HttpServletRequest request, HttpServletResponse response, DocumentPage page)
            throws ServletException, IOException {
        request.setAttribute("documents", page);
        if (page.resume()!=null && page.resume().id()==0) CreateToken.issue(request,"resume",page.studentId());
        request.setAttribute("certificateBlock", DocumentService.blockedReason(page));
        boolean student = Web.getLoginUser(request).getAccountType() == jp.m.multi.dto.auth.AccountType.STUDENT;
        request.setAttribute("activeTab", "documents");
        PageView.render(request, response, student ? "履歴書・証明書" : "履歴書",
                "career", "documents/index");
    }
}
