package jp.m.multi.dto.grades;

import java.math.BigDecimal;

/** version が null のときだけ未入力からの初回保存。 */
public record GradeEdit(int year, int term, long offering, long student, Long version,
        BigDecimal score, boolean publish) {
    public GradeEdit {
        if (year < 1000 || year > 9998 || term < 1 || term > 2 || offering <= 0 || student <= 0
                || version != null && version < 0) {
            throw new IllegalArgumentException("年度・学期・履修の指定を確認してください。");
        }
        checkScore(score);
    }

    public static BigDecimal parseScore(String raw) {
        if (raw == null || !raw.matches("[0-9]{1,3}(?:\\.[0-9]{1,30})?")) {
            throw new IllegalArgumentException("評価点は0〜100の数値で入力してください。小数は30桁までです。");
        }
        BigDecimal score = new BigDecimal(raw);
        checkScore(score);
        return score;
    }

    private static void checkScore(BigDecimal score) {
        if (score == null || score.signum() < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0 || score.scale() > 30) {
            throw new IllegalArgumentException("評価点は0〜100の範囲で、小数は30桁までです。");
        }
    }
}
