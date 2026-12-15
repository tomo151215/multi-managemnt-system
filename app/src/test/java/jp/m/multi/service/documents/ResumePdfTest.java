package jp.m.multi.service.documents;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import javax.imageio.ImageIO;
import jp.m.multi.dto.documents.DocumentPage;
import jp.m.multi.dto.documents.DocumentPage.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import jp.m.multi.service.academic.JapanesePdfFont;
import org.junit.jupiter.api.Test;

class ResumePdfTest {
    private static final LocalDate TODAY = LocalDate.of(2026,12,13);

    private static DocumentPage sample(String motivation, Photo photo, String phone) {
        var resume = new Resume(11, 1, "応募用", TODAY, "田中 太郎", null, null, null, null,
                "宮崎市", null, phone, "student@example.ac.jp", motivation, null, null,
                List.of(new Entry(2, 1, "EDUCATION", 2025, 4, "情報処理科 入学", false)));
        return new DocumentPage(12, null, null, null, List.of(), resume, photo, "専門学校", TODAY);
    }

    @Test
    void refusesUnexpectedImageTypesOversizeAndUntrustedStorageKeys() {
        assertThrows(IllegalArgumentException.class, () -> ResumePhotos.decode(new byte[14]));
        assertThrows(IllegalArgumentException.class, () -> ResumePhotos.decode(new byte[ResumePhotos.MAX_BYTES + 1]));
        assertThrows(IllegalArgumentException.class, () -> ResumePhotos.read(
                new Photo("../student.jpg", "image/jpeg", 9), key -> fail("Unexpected resource read")));
    }

    @Test
    void missingRequiredFieldsBlockOnlyPdfExport() {
        var sample = sample(null, null, null);
        assertDoesNotThrow(() -> DocumentService.validate(sample.resume()));
        String error = assertThrows(IllegalArgumentException.class, () -> ResumePdf.validate(sample)).getMessage();
        assertTrue(error.contains("写真"));
        assertTrue(error.contains("電話番号"));
    }

    @Test
    void landscapeSpreadPreviewsTheRenderedJapanesePdfAndRejectsOverflow() throws IOException {
        try (var pdf = new PDDocument()) {
            JapanesePdfFont.load(pdf);
        } catch (IllegalStateException unavailable) {
            assumeTrue(false, unavailable.getMessage());
        }
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(30, 40, BufferedImage.TYPE_INT_RGB), "png", bytes);
        var photo = new Photo("fixture.png", "image/png", bytes.size());
        var page = sample("志望動機の本文です。".repeat(8), photo, "000-0000-0000");
        byte[] output = ResumePdf.render(page, bytes.toByteArray());
        assertTrue(ResumePdf.preview(output).startsWith("iVBOR"));
        try (var pdf = Loader.loadPDF(output)) {
            assertEquals(1, pdf.getNumberOfPages());
            assertEquals(PDRectangle.A3.getHeight(), pdf.getPage(0).getMediaBox().getWidth(), .01);
            assertEquals(PDRectangle.A3.getWidth(), pdf.getPage(0).getMediaBox().getHeight(), .01);
            // 一部フォントのToUnicodeでは「門」などが康熙部首として抽出される。
            String text = Normalizer.normalize(new PDFTextStripper().getText(pdf), Normalizer.Form.NFKC);
            assertTrue(text.contains("専門学校"));
            assertTrue(text.contains("情報処理科"));
        }
        var overflow = sample("内容".repeat(1200), photo, "000-0000-0000");
        assertThrows(IllegalArgumentException.class, () -> ResumePdf.render(overflow, bytes.toByteArray()));
    }
}
