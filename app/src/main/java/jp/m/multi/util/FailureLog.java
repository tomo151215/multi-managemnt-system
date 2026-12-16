package jp.m.multi.util;

import java.sql.SQLException;

public final class FailureLog {
    private FailureLog() { }

    /** 例外本文・要求パラメーターを含めず、障害の種類とアプリ内の発生位置を記録する。 */
    public static String summary(Throwable error) {
        StringBuilder summary = new StringBuilder();
        for (int i = 0; error != null && i < 4; i++, error = error.getCause()) {
            if (i != 0) summary.append(" -> ");
            summary.append(error.getClass().getName());
            if (error instanceof SQLException sql) {
                String state = sql.getSQLState();
                if (state != null && state.matches("[0-9A-Z]{5}")) summary.append(" SQLState=").append(state);
                summary.append(" code=").append(sql.getErrorCode());
            }
            for (StackTraceElement frame : error.getStackTrace()) {
                if (frame.getClassName().startsWith("jp.m.multi.")) {
                    summary.append(" at ").append(frame.getClassName()).append('.')
                            .append(frame.getMethodName()).append(':').append(frame.getLineNumber());
                    break;
                }
            }
        }
        return summary.toString();
    }
}
