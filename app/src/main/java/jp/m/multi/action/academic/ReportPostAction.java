package jp.m.multi.action.academic;

import static jp.m.multi.action.academic.StudentRecordPage.value;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

/** 出席PDFの学校連絡事項をURL・セッション・DBに残さない。 */
public final class ReportPostAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        byte[] pdf;
        String filename;
        try {
            var service = AppContext.from(request.getServletContext()).getStudentInfoService();
            var actor = Web.getLoginUser(request);
            long student = StudentRecordPage.studentId(request);
            var keys = request.getParameterMap().keySet();
            switch (value(request, "kind", "")) {
                case "attendance" -> {
                    if (!Set.of("csrfToken","student","kind","from","through","note").containsAll(keys)) {
                        throw new IllegalArgumentException("出席記録の出力条件を確認してください。");
                    }
                    pdf = service.attendancePdf(actor, student, LocalDate.parse(value(request, "from", "")),
                            LocalDate.parse(value(request, "through", "")), value(request, "note", ""));
                    filename = "attendance.pdf";
                }
                case "grades" -> {
                    if (!Set.of("csrfToken","student","kind","year","term").containsAll(keys)) {
                        throw new IllegalArgumentException("成績記録の出力条件を確認してください。");
                    }
                    pdf = service.gradesPdf(actor, student, Integer.parseInt(value(request, "year", "")),
                            Integer.parseInt(value(request, "term", "")));
                    filename = "grades.pdf";
                }
                default -> throw new IllegalArgumentException("出席・成績の帳票を選択してください。");
            }
        } catch (DateTimeParseException | NumberFormatException e) {
            Web.error(request, response, 400, "出力期間・生徒の指定を確認してください。");
            return;
        } catch (IllegalArgumentException e) {
            // PDFBox の例外には入力文字やファイルの情報が入ることがある。
            String message = e.getMessage() != null && e.getMessage().endsWith("。") ? e.getMessage()
                    : "帳票に出力できない文字があります。入力内容と日本語フォントを確認してください。";
            Web.error(request, response, 400, message);
            return;
        } catch (NoSuchElementException e) {
            Web.error(request, response, 404, "指定された生徒は見つかりません。");
            return;
        } catch (SecurityException e) {
            Web.error(request, response, 403, "教職員のみ出力できます。");
            return;
        } catch (IOException | IllegalStateException e) {
            Web.error(request, response, 500, "帳票を作成できませんでした。サーバーの帳票用日本語フォントを確認してください。");
            return;
        }
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        response.setHeader("Cache-Control", "private, no-store");
        response.setContentLength(pdf.length);
        response.getOutputStream().write(pdf);
    }
}
