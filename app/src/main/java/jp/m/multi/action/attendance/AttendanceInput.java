package jp.m.multi.action.attendance;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import jp.m.multi.dto.attendance.AttendancePage.*;

/** 1入力に1つの値だけを認め、同じ生徒・時限を重複指定したリクエストを拒否する。 */
final class AttendanceInput {
    private final Map<String, String[]> parameters;

    AttendanceInput(Map<String, String[]> parameters) {
        this.parameters = parameters;
        if (parameters.values().stream().anyMatch(values -> values.length != 1)) {
            throw new IllegalArgumentException("同じ項目を複数指定できません。");
        }
    }

    private String get(String name, String fallback) {
        return parameters.containsKey(name) ? parameters.get(name)[0] : fallback;
    }

    private long number(String name) { return Long.parseLong(get(name, "0")); }

    private boolean checked(String name) {
        String value = get(name, "0");
        if (!Set.of("0","1").contains(value)) throw new IllegalArgumentException("選択条件が不正です。");
        return value.equals("1");
    }

    Filter filter(LocalDate today) {
        if (!Set.of("date","tab","scope","q","order","lesson","batch","student").containsAll(parameters.keySet())) {
            throw new IllegalArgumentException("指定できない検索条件です。");
        }
        return new Filter(get("tab", "classes"), LocalDate.parse(get("date", today.toString())), get("scope", "mine"),
                get("q", "").strip(), get("order", "time"), number("lesson"), checked("batch"), number("student"));
    }

    String operation() { return get("operation", ""); }

    Submission submission() {
        Map<Long,Long> versions = new HashMap<>();
        Map<Long,Map<Long,String>> marks = new HashMap<>();
        var fields = Set.of("date","lesson","csrfToken","batch","overwrite","operation");
        for (String key : parameters.keySet()) {
            if (key.matches("v_[1-9][0-9]*")) {
                versions.put(Long.parseLong(key.substring(2)), number(key));
            } else if (key.matches("m_[1-9][0-9]*_[1-9][0-9]*")) {
                String[] pair = key.split("_");
                marks.computeIfAbsent(Long.parseLong(pair[1]), k -> new HashMap<>())
                        .put(Long.parseLong(pair[2]), get(key, ""));
            } else if (!fields.contains(key)) {
                throw new IllegalArgumentException("出欠の指定が正しくありません。");
            }
        }
        return new Submission(LocalDate.parse(get("date", "")), number("lesson"), checked("batch"),
                checked("overwrite"), versions, marks);
    }

    NoticeChange notice() {
        var fields = Set.of("date","student","csrfToken","version","whole","operation","replace");
        Map<Long,String> codes = new HashMap<>();
        for (String key : parameters.keySet()) {
            if (key.matches("period_[1-9][0-9]*")) {
                if (!get(key, "").isEmpty()) codes.put(Long.parseLong(key.substring(7)), get(key, ""));
            } else if (!fields.contains(key)) {
                throw new IllegalArgumentException("事前連絡の指定が正しくありません。");
            }
        }
        if (!parameters.containsKey("version") || (number("version") >= 0 && !checked("replace"))) {
            throw new IllegalArgumentException("変更・削除する連絡を確認してください。");
        }
        return new NoticeChange(LocalDate.parse(get("date", "")), number("student"), number("version"),
                get("whole", ""), codes, operation().equals("delete"));
    }
}
