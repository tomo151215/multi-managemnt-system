package jp.m.multi.action.settings;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AccountRegistration;
import jp.m.multi.dto.settings.StaffProfile;
import jp.m.multi.service.settings.AccountAdminService;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class AccountPostAction extends Action {
    private static final String LIST = "/app/settings/index?tab=account";

    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STAFF_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        AccountAdminService service = AppContext.from(request.getServletContext()).getAccountAdminService();
        LoginUserDto actor = Web.getLoginUser(request);
        String operation = field(request, "operation");
        long id = 0;
        try {
            if (request.getParameterMap().values().stream().anyMatch(values -> values.length != 1)) {
                throw new IllegalArgumentException("入力項目が重複しています。画面を開き直してください。");
            }
            if ("issue".equals(operation)) {
                issue(request, response, service, actor);
                return;
            }
            try {
                id = Long.parseLong(field(request, "target"));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("一覧から対象者を選択してください。");
            }
            String revision = field(request, "revision");
            String message;
            if ("profile".equals(operation)) {
                saveStaff(request, response, service, actor, id, revision);
                return;
            } else if ("reset".equals(operation)) {
                char[] password = secret(request, "newPassword");
                char[] confirmation = secret(request, "confirmation");
                try {
                    service.resetPassword(actor, id, revision, "yes".equals(field(request, "verified")),
                            password, confirmation);
                } finally {
                    Arrays.fill(password, '\0');
                    Arrays.fill(confirmation, '\0');
                }
                message = "パスワードを再設定しました。";
            } else if ("exit".equals(operation) || "retire".equals(operation)) {
                boolean staff = "retire".equals(operation);
                service.stop(actor, id, revision, "yes".equals(field(request, "confirmed")),
                        staff ? AccountType.STAFF : AccountType.STUDENT, staff ? date(request, "employmentEnd") : null);
                if (actor.getAccountId() == id) {
                    request.getSession(false).invalidate();
                    Web.redirect(request, response, "/app/auth/login?reason=required");
                    return;
                }
                message = "アカウントを停止しました。過去の記録は保持されます。";
            } else {
                throw new IllegalArgumentException("一覧から操作を選び直してください。");
            }
            request.getSession(false).setAttribute("accountNotice", message);
            Web.redirect(request, response, LIST);
        } catch (IllegalArgumentException e) {
            if ("issue".equals(operation) && "account".equals(field(request, "tab"))) {
                request.setAttribute("accountError", e.getMessage());
                PageView.render(request, response, "設定", "settings", "settings/index");
                return;
            }
            request.getSession(false).setAttribute("accountError", e.getMessage());
            Web.redirect(request, response, LIST + (id > 0 ? "&target=" + id : ""));
        } catch (SecurityException e) {
            Web.error(request, response, 403, "操作できる教職員アカウントを確認できませんでした。");
        }
    }

    private static void saveStaff(HttpServletRequest request, HttpServletResponse response,
            AccountAdminService service, LoginUserDto actor, long id, String revision)
            throws SQLException, IOException, ServletException {
        if (!"account".equals(field(request, "tab"))) {
            throw new IllegalArgumentException("一覧から教職員を選択してください。");
        }
        var current = service.staffProfile(actor, id);
        if (!current.revision().equals(revision)) {
            throw new IllegalArgumentException("対象者の情報が変更されました。最新の内容を確認してください。");
        }
        try {
            var basic = new AccountRegistration(AccountType.STAFF, current.basic().email(), field(request, "familyName"),
                    field(request, "givenName"), field(request, "familyKana"), field(request, "givenKana"), null,
                    field(request, "employmentType"), field(request, "employmentStatus"), date(request, "employmentStart"),
                    date(request, "statusSince"), date(request, "employmentEnd"));
            service.saveStaff(actor, new StaffProfile(id, revision, basic, date(request, "birthDate"),
                    optional(request, "gender"), optional(request, "phone"), optional(request, "contactEmail")));
        } catch (IllegalArgumentException e) {
            request.setAttribute("staffProfile", current);
            request.setAttribute("retryProfile", true);
            request.setAttribute("accountError", e.getMessage());
            PageView.render(request, response, "教職員の基本情報", "settings", "settings/index");
            return;
        }
        request.getSession(false).setAttribute("accountNotice", "教職員の基本情報を更新しました。");
        Web.redirect(request, response, LIST + "&target=" + id);
    }

    private static String optional(HttpServletRequest request, String key) {
        String value = field(request, key);
        return value.isEmpty() ? null : value;
    }

    private static void issue(HttpServletRequest request, HttpServletResponse response,
            AccountAdminService service, LoginUserDto actor) throws SQLException, IOException, ServletException {
        String issue = field(request, "issue");
        if (!"account".equals(field(request, "tab")) || !("STUDENT".equals(issue) || "STAFF".equals(issue))) {
            throw new IllegalArgumentException("発行するアカウントの利用者区分を確認してください。");
        }
        AccountRegistration registration = new AccountRegistration(AccountType.valueOf(issue), field(request, "email"),
                field(request, "familyName"), field(request, "givenName"), field(request, "familyKana"),
                field(request, "givenKana"), field(request, "studentNumber"), field(request, "employmentType"),
                field(request, "employmentStatus"), date(request, "employmentStart"), date(request, "statusSince"),
                date(request, "employmentEnd"));
        char[] password = service.issue(actor, registration);
        try {
            // 紙への転記用。セッション、URL、ログには残さず発行した応答だけに表示する。
            request.setAttribute("issuedAccount", registration);
            request.setAttribute("issuedPassword", new String(password));
            PageView.render(request, response, "設定", "settings", "settings/index");
        } finally {
            request.removeAttribute("issuedPassword");
            Arrays.fill(password, '\0');
        }
    }

    private static String field(HttpServletRequest request, String key) {
        String value = Web.singleParameter(request, key);
        return value == null ? "" : value.strip();
    }

    private static char[] secret(HttpServletRequest request, String key) {
        String value = Web.singleParameter(request, key);
        return value == null ? new char[0] : value.toCharArray();
    }

    private static LocalDate date(HttpServletRequest request, String key) {
        String value = field(request, key);
        try {
            return value.isEmpty() ? null : LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("正しい日付を入力してください。");
        }
    }
}
