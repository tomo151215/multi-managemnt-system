package jp.m.multi.action.grades;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ConcurrentModificationException;
import java.util.StringJoiner;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.grades.GradeEdit;
import jp.m.multi.util.Web;

import static jp.m.multi.action.grades.IndexGetAction.value;

public final class IndexPostAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            var filter = IndexGetAction.filter(request, 0, true);
            int term = Integer.parseInt(value(request, "period", "0"));
            if (!filter.tab().equals("registration") || filter.term() != 0 && filter.term() != term) {
                throw new IllegalArgumentException("成績登録画面で対象学期を確認してください。");
            }
            boolean publish = switch (value(request, "visibility", "")) {
                case "PUBLIC" -> true;
                case "PRIVATE" -> false;
                default -> throw new IllegalArgumentException("公開・非公開を選択してください。");
            };
            String version = value(request, "version", "");
            var edit = new GradeEdit(filter.year(), term, Long.parseLong(value(request, "offering", "0")),
                    Long.parseLong(value(request, "student", "0")), version.equals("new") ? null : Long.valueOf(version),
                    GradeEdit.parseScore(value(request, "score", "")), publish);
            var service = AppContext.from(request.getServletContext()).getGradeService();
            service.save(Web.getLoginUser(request), edit);
            var params = new StringJoiner("&");
            IndexGetAction.context(request, filter).forEach((key, raw) ->
                    params.add(key + "=" + URLEncoder.encode(raw, StandardCharsets.UTF_8)));
            request.getSession().setAttribute(IndexGetAction.NOTICE, true);
            Web.redirect(request, response, "/app/grades/index?" + params);
        } catch (NumberFormatException e) {
            Web.error(request, response, 400, "対象の生徒・科目を選び直してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (ConcurrentModificationException e) {
            Web.error(request, response, 409, e.getMessage());
        } catch (SecurityException e) {
            Web.error(request, response, 403, e.getMessage());
        }
    }
}
