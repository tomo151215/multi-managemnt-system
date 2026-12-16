package jp.m.multi.dto.academic;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** period は前期=1・後期=2・年間=3。生徒向けの行は未公開点を保持しない。 */
public record GradeDto(int period, long subjectId, String subject, String requirement, String state,
        BigDecimal score, String band, Integer standing, int population,
        BigDecimal mean, BigDecimal deviation) {
    /** 本人向けには未公開・未確定の行も残すが、集計人数を含む値は渡さない。 */
    public GradeDto forStudent() {
        return "PUBLIC".equals(state) ? this
                : new GradeDto(period, subjectId, subject, requirement, state, null, null, null, 0, null, null);
    }

    /** 年間平均の丸めは表示時だけ。学期の訂正欄には保存値をそのまま戻す。 */
    public String getScoreLabel() {
        if (score == null) return null;
        return (period == 3 ? score.setScale(2, RoundingMode.HALF_UP) : score.stripTrailingZeros()).toPlainString();
    }

    public BigDecimal getSummaryScore() {
        return score == null ? null : score.setScale(period == 3 ? 2 : 3, RoundingMode.HALF_UP);
    }

    public record Summary(int subjects, int publishedMarks, BigDecimal mean) { }
}
