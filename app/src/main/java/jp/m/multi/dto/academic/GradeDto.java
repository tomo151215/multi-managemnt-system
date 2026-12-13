package jp.m.multi.dto.academic;

import java.math.BigDecimal;

/** period は前期=1・後期=2・年間=3。生徒向けの行は未公開点を保持しない。 */
public record GradeDto(int period, long subjectId, String subject, String requirement, String state,
        BigDecimal score, String band, Integer standing, int population,
        BigDecimal mean, BigDecimal deviation) {
    public record Summary(int subjects, int publishedMarks, BigDecimal mean) { }
}
