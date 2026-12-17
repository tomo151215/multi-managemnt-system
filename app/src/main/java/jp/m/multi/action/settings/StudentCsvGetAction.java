package jp.m.multi.action.settings;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.dto.settings.StudentCsv;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class StudentCsvGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req, HttpServletResponse res)
            throws IOException, ServletException {
        if ("1".equals(Web.singleParameter(req, "template"))) {
            res.setContentType("text/csv;charset=UTF-8");
            res.setHeader("Content-Disposition", "attachment; filename=\"students.csv\"");
            res.setHeader("Cache-Control", "private, no-store");
            String header = "\ufeff" + String.join(",", StudentCsv.COLUMNS) + "\r\n";
            res.getOutputStream().write(header.getBytes(StandardCharsets.UTF_8));
            return;
        }
        render(req, res);
    }

    static void render(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
        req.setAttribute("activeTab", "student-csv");
        req.setAttribute("csvColumns", StudentCsv.FIELDS);
        int year = LocalDate.now(ZoneId.of("Asia/Tokyo")).getYear();
        req.setAttribute("csvExample", "S" + year + "001,s" + year
                + "001@example.invalid,見本,花子,みほん,はなこ," + (year - 18) + "-04-12,,,,,,");
        PageView.render(req, res, "生徒のCSV一括登録", "settings", "settings/student-csv");
    }
}
