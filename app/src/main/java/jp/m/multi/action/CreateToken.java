package jp.m.multi.action;

import jakarta.servlet.http.HttpServletRequest;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;
import jp.m.multi.util.Web;

/** 版番号のない新規登録を同じ画面から二重送信させない。入力内容はセッションに保存しない。 */
public record CreateToken(String operation, long owner, String token) implements Serializable {
    private static final String KEY = CreateToken.class.getName();

    public static void issue(HttpServletRequest request, String operation, long owner) {
        var session = request.getSession();
        var item = new CreateToken(operation, owner, UUID.randomUUID().toString());
        synchronized (session) {
            var pending = new ArrayList<CreateToken>();
            if (session.getAttribute(KEY) instanceof CreateToken[] items) pending.addAll(Arrays.asList(items));
            if (pending.size() >= 32) pending.removeFirst();
            pending.add(item);
            session.setAttribute(KEY, pending.toArray(CreateToken[]::new));
        }
        request.setAttribute("createToken", item.token());
    }

    public static void consume(HttpServletRequest request, String operation, long owner) {
        var item = new CreateToken(operation, owner, Web.singleParameter(request, "createToken"));
        var session = request.getSession();
        synchronized (session) {
            if (session.getAttribute(KEY) instanceof CreateToken[] items) {
                var pending = new ArrayList<>(Arrays.asList(items));
                if (pending.remove(item)) {
                    session.setAttribute(KEY, pending.toArray(CreateToken[]::new));
                    return;
                }
            }
        }
        throw new IllegalArgumentException("この登録画面は使用済みか期限切れです。一覧で保存状況を確認してください。");
    }
}
