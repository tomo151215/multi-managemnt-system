package jp.m.multi.action.academic;

import static jp.m.multi.action.academic.StudentRecordPage.value;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ConcurrentModificationException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.academic.StudentEdit;
import jp.m.multi.service.PhotoImage;
import jp.m.multi.util.Web;

public final class StudentPostAction extends Action {
    static final String NOTICE = "savedStudentId";
    private static final Set<String> PROFILE = Set.of("csrfToken", "operation", "student", "version",
            "family", "given", "familyKana", "givenKana", "birthDate", "gender", "phone", "contactEmail",
            "postalCode", "address", "addressKana");
    private static final Set<String> EXIT = Set.of("csrfToken", "operation", "student", "version", "kind", "date", "confirmed");
    private static final Set<String> CORRECT_EXIT = Set.of("csrfToken", "operation", "student", "version",
            "exitVersion", "kind", "date", "confirmed");

    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            long student = StudentRecordPage.studentId(request);
            long version = Long.parseLong(value(request, "version", ""));
            var actor = Web.getLoginUser(request);
            var service = AppContext.from(request.getServletContext()).getStudentInfoService();
            var fields = request.getParameterMap().keySet();
            String operation = value(request, "operation", "");
            if (operation.equals("photo") && Set.of("csrfToken","operation","student","version").equals(fields)) {
                if(request.getContentType()==null || !request.getContentType().regionMatches(true,0,"multipart/form-data",0,19))
                    throw new IllegalArgumentException(PhotoImage.LIMIT);
                var files=request.getParts().stream().filter(p->p.getSubmittedFileName()!=null).toList();
                if(files.size()!=1 || !files.getFirst().getName().equals("photo"))
                    throw new IllegalArgumentException(PhotoImage.LIMIT);
                try(var in=files.getFirst().getInputStream()) {
                    service.updatePhoto(actor,student,version,in.readNBytes(PhotoImage.MAX_BYTES+1));
                }
            } else if (operation.equals("profile") && PROFILE.equals(fields)) {
                String birth = value(request, "birthDate", null);
                service.updateProfile(actor, new StudentEdit(student, version, value(request, "family", null),
                        value(request, "given", null), value(request, "familyKana", null), value(request, "givenKana", null),
                        birth == null ? null : LocalDate.parse(birth), value(request, "gender", null),
                        value(request, "phone", null), value(request, "contactEmail", null),
                        value(request, "postalCode", null), value(request, "address", null), value(request, "addressKana", null)));
            } else if (operation.equals("exit") && EXIT.equals(fields) && value(request, "confirmed", "").equals("yes")) {
                service.registerExit(actor, student, version, value(request, "kind", ""), LocalDate.parse(value(request, "date", "")));
            } else if (operation.equals("correctExit") && CORRECT_EXIT.equals(fields) && value(request, "confirmed", "").equals("yes")) {
                service.registerExit(actor, student, version, value(request, "kind", ""),
                        LocalDate.parse(value(request, "date", "")), Long.valueOf(value(request, "exitVersion", "")));
            } else {
                throw new IllegalArgumentException("入力項目と登録内容の確認欄を確認してください。");
            }
            request.getSession().setAttribute(NOTICE, student);
            Web.redirect(request, response, "/app/academic/students?student=" + student);
        } catch (NumberFormatException | DateTimeParseException e) {
            Web.error(request, response, 400, "対象の生徒と日付を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (ConcurrentModificationException e) {
            Web.error(request, response, 409, e.getMessage());
        } catch (SecurityException e) {
            Web.error(request, response, 403, "教職員のみ生徒情報を更新できます。");
        }
    }
}
