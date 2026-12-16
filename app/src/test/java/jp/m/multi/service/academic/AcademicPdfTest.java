package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.m.multi.dao.academic.StudentAttendanceDao.PeriodTotal;
import jp.m.multi.dto.academic.AttendanceDto;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 要件 11.2。日本語フォントを設定できる環境でテキストと改ページを検証する。 */
class AcademicPdfTest {
    private static final LocalDate FROM = LocalDate.of(2026, 4, 1);
    private static final LocalDate TODAY = LocalDate.of(2026, 9, 9);
    private static final AcademicPdf.Header HEADER = new AcademicPdf.Header("試験学校", "試験 生徒", "T001", TODAY,
            List.of(new Membership(2026, 1, FROM, TODAY, "ENROLLED", "情報処理科", "情報処理コース",
                    1, "1年A組", null, true, true)));

    @BeforeEach void hasFont() {
        assumeTrue(System.getProperty("mms.pdf.font") != null
                || Files.isReadable(Path.of("C:/Windows/Fonts/NotoSansJP-VF.ttf"))
                || Files.isReadable(Path.of("/usr/share/fonts/opentype/ipafont-gothic/ipag.ttf")));
    }

    static AcademicPdf.Grades grades() {
        return new AcademicPdf.Grades(HEADER, 2026, 0, List.of(
                new GradeDto(1, 1, "数学", "REQUIRED", "PRIVATE", new BigDecimal("80"), null, 1, 1, null, null),
                new GradeDto(2, 1, "数学", "REQUIRED", "PUBLIC", new BigDecimal("79"), null, 1, 1, null, null),
                new GradeDto(3, 1, "数学", null, "PRIVATE", new BigDecimal("79.5"), "B", 1, 1, null, null),
                new GradeDto(1, 2, "情報", "ELECTIVE", "MISSING", null, null, null, 0, null, null),
                new GradeDto(3, 2, "情報", null, "UNAVAILABLE", null, null, null, 0, null, null)));
    }

    static AcademicPdf.Attendance attendance(String note) {
        return new AcademicPdf.Attendance(HEADER, FROM, TODAY, note,
                List.of(new PeriodTotal(2026, "数学", 20, 16, 1, 1, 2, 1)),
                Map.of(2026, List.of(new AttendanceDto.Subject("数学", 60, 36, 40, 0, true, false,
                    List.of(new AttendanceDto.Segment(1, FROM, TODAY, 5, 8, 8, 8))))));
    }

    @Test void includesNonPublicMarksAnnualAverageAndMissingState() throws IOException {
        try (var doc = Loader.loadPDF(AcademicPdf.grades(grades()))) {
            // Noto Sans JP の ToUnicode が「非」を同じ字形の康熙部首「⾮」に対応付ける環境がある。
            String text = Normalizer.normalize(new PDFTextStripper().getText(doc), Normalizer.Form.NFKC);
            for (String label : List.of("試験学校", "情報処理科", "非公開", "79.5", "未入力", "算出不可", "B")) {
                assertTrue(text.contains(label), label);
            }
        }
    }

    @Test void includesFullNoteEvenWhenItNeedsAnotherPage() throws IOException {
        try (var doc = Loader.loadPDF(AcademicPdf.attendance(attendance("学校連絡\n".repeat(39) + "連絡終了")))) {
            assertTrue(doc.getNumberOfPages() > 1);
            String text = Normalizer.normalize(new PDFTextStripper().getText(doc), Normalizer.Form.NFKC);
            for (String label : List.of("T001", "出席実績", "80.00%", "77.50%", "連絡終了")) {
                assertTrue(text.contains(label), label);
            }
        }
    }
}
