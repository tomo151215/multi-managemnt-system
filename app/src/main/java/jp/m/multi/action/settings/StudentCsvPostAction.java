package jp.m.multi.action.settings;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.StudentCsv;
import jp.m.multi.util.Web;

public final class StudentCsvPostAction extends Action {
    private static final Set<String> CHECK = Set.of("csrfToken", "operation");
    private static final Set<String> REGISTER = Set.of("csrfToken", "operation", "confirmed", "createToken", "payload");
    private static final String INVALID = "CSVファイルを1つ選択してください。";
    private static final String SIZE = "空でない256 KiB以内のCSVを選択してください。";
    private static final String RETRY = "確認内容が無効です。CSVを再度選択してください。";

    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req, HttpServletResponse res)
            throws SQLException, IOException, ServletException {
        var actor = Web.getLoginUser(req);
        var service = AppContext.from(req.getServletContext()).getAccountAdminService();
        byte[] data = null;
        try {
            boolean confirm = "register".equals(Web.singleParameter(req, "operation"));
            if (req.getQueryString() != null || !(confirm ? REGISTER : CHECK).equals(req.getParameterMap().keySet())
                    || req.getParameterMap().values().stream().anyMatch(items -> items.length != 1))
                throw new IllegalArgumentException(RETRY);
            if (confirm) {
                if (!"yes".equals(Web.singleParameter(req, "confirmed"))) throw new IllegalArgumentException(RETRY);
                data = decode(Web.singleParameter(req, "payload"));
                // CSV本体やパスワードをセッションに保存せず、操作者・ファイル内容・送信元画面を照合。
                try {
                    CreateToken.consume(req, operation(data), actor.getAccountId());
                } catch (IllegalArgumentException stale) {
                    error(req, res, 409, RETRY);
                    return;
                }
            } else {
                if (!"check".equals(Web.singleParameter(req, "operation"))) throw new IllegalArgumentException(RETRY);
                data = upload(req);
                if (data.length > StudentCsv.MAX_BYTES) {
                    error(req, res, 413, SIZE);
                    return;
                }
            }
            try (var result = service.studentCsv(actor, data, confirm)) {
                var csv = result.csv();
                if (!csv.issues().isEmpty()) {
                    res.setStatus(confirm ? 409 : 422);
                    req.setAttribute("csvIssues", csv.issues());
                } else if (confirm) {
                    req.setAttribute("csvIssued", result);
                    req.setAttribute("csvRows", csv.rows());
                } else {
                    CreateToken.issue(req, operation(data), actor.getAccountId());
                    req.setAttribute("csvPayload", Base64.getEncoder().encodeToString(data));
                    req.setAttribute("csvRows", csv.rows());
                }
                StudentCsvGetAction.render(req, res);
            }
        } catch (SecurityException denied) {
            Web.error(req, res, 403, "操作できる教職員アカウントを確認できませんでした。");
        } catch (IllegalArgumentException invalid) {
            String reason = invalid.getMessage();
            if (!INVALID.equals(reason) && !RETRY.equals(reason)
                    && !"有効なプロフィール画像がありません。画像を登録してから再度お試しください。".equals(reason))
                throw invalid;
            error(req, res, 400, reason);
        } catch (SQLException failure) {
            if (failure.getErrorCode() != 1205 && failure.getErrorCode() != 1213) throw failure;
            error(req, res, 409, "同時に更新されました。再読み込みして確認してください。");
        } finally {
            if (data != null) Arrays.fill(data, (byte) 0);
            req.removeAttribute("csvPayload");
            req.removeAttribute("csvIssued");
            req.removeAttribute("csvRows");
        }
    }

    private static void error(HttpServletRequest req, HttpServletResponse res, int status, String reason)
            throws IOException, ServletException {
        res.setStatus(status);
        req.setAttribute("csvError", reason);
        StudentCsvGetAction.render(req, res);
    }

    static String operation(byte[] data) {
        try {
            return "student-csv/" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static byte[] upload(HttpServletRequest req) throws IOException, ServletException {
        if (req.getContentType() == null || !req.getContentType().regionMatches(true, 0, "multipart/form-data", 0, 19))
            throw new IllegalArgumentException(INVALID);
        var files = req.getParts().stream().filter(part -> part.getSubmittedFileName() != null).toList();
        if (files.size() != 1 || !"csv".equals(files.getFirst().getName())
                || !files.getFirst().getSubmittedFileName().toLowerCase(Locale.ROOT).endsWith(".csv"))
            throw new IllegalArgumentException(INVALID);
        var part = files.getFirst();
        try (var in = part.getInputStream()) {
            return in.readNBytes(StudentCsv.MAX_BYTES + 1);
        } finally {
            part.delete();
        }
    }

    static byte[] decode(String value) {
        if (value == null || value.isEmpty() || value.length() > (StudentCsv.MAX_BYTES + 2) / 3 * 4)
            throw new IllegalArgumentException(RETRY);
        byte[] data;
        try {
            data = Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException malformed) {
            throw new IllegalArgumentException(RETRY);
        }
        if (data.length > StudentCsv.MAX_BYTES) throw new IllegalArgumentException(RETRY);
        return data;
    }
}
