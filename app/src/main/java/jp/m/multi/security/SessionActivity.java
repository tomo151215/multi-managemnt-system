package jp.m.multi.security;

import java.io.Serializable;

/** 天気の自動取得が Tomcat の最終アクセス時刻を更新しても、無操作時間は延長しない。 */
public final class SessionActivity implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final String KEY = SessionActivity.class.getName();
    private final long timeoutMillis;
    private long lastActivity;

    public SessionActivity(int timeoutSeconds, long now) {
        this.timeoutMillis = timeoutSeconds * 1000L;
        this.lastActivity = now;
    }

    public synchronized boolean accept(String path, long now) {
        if (now - lastActivity >= timeoutMillis) return false;
        if (!"/weather/forecast".equals(path)) lastActivity = Math.max(now, lastActivity);
        return true;
    }
}
