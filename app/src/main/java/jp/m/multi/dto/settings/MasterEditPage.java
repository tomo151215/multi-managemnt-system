package jp.m.multi.dto.settings;

import java.util.List;
import jp.m.multi.dto.settings.SchoolSettings.Option;

public record MasterEditPage(Kind kind, List<Row> rows, List<Option> departments, String query, boolean newest) {
    public enum Kind {
        DEPARTMENT("department", "学科", "curriculum", 120),
        COURSE("course", "コース", "curriculum", 120),
        CLASS("class", "年度クラス", "curriculum", 100),
        SUBJECT("subject", "科目", "curriculum", 150),
        ROOM("room", "教室", "classroom", 120),
        QUALIFICATION("qualification", "資格", "certificate", 200);

        private final String key, label, tab;
        private final int limit;

        Kind(String key, String label, String tab, int limit) {
            this.key = key;
            this.label = label;
            this.tab = tab;
            this.limit = limit;
        }

        public String getKey() { return key; }
        public String getLabel() { return label; }
        public String getTab() { return tab; }
        public int getLimit() { return limit; }

        public static Kind parse(String key) {
            for (Kind kind : values()) if (kind.key.equals(key)) return kind;
            throw new IllegalArgumentException("訂正する項目を選択してください。");
        }
    }

    public record Row(long id, long version, String name, String value, String detail,
                      String readOnlyReason, String fixedValueReason) { }
}
