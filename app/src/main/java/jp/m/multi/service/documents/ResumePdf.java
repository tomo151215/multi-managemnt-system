package jp.m.multi.service.documents;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Period;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.documents.DocumentPage;
import jp.m.multi.dto.documents.DocumentPage.Resume;
import jp.m.multi.service.academic.JapanesePdfFont;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;

/** 固定文字サイズで内容を折り返す。印刷領域を超えた場合はPDFを返さない。 */
public final class ResumePdf {
    private static final PDRectangle PAPER = new PDRectangle(PDRectangle.A3.getHeight(), PDRectangle.A3.getWidth());
    private static final float X = 66, RIGHT = 650, WIDTH = 488;
    private static final Color INK = Color.BLACK;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu年M月d日");
    private static final String TOO_LARGE = "履歴書の所定欄に収まりません。経歴や本文の長さ、改行を見直して保存してください。";
    private final PDPageContentStream out;
    private final PDType0Font font;

    private ResumePdf(PDPageContentStream out, PDType0Font font) {
        this.out = out;
        this.font = font;
    }

    public static void validate(DocumentPage page) {
        Resume r = page.resume();
        List<String> missing = new ArrayList<>();
        if (blank(r.fullName())) missing.add("氏名");
        if (page.photo() == null) missing.add("写真");
        if (r.writtenOn() == null) missing.add("記載日");
        if (blank(r.address())) missing.add("住所");
        if (blank(r.phone())) missing.add("電話番号");
        if (blank(r.email())) missing.add("連絡先メール");
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("PDF出力には" + String.join("・", missing) + "を入力して保存してください。");
        }
        if (!r.email().matches("[^\\s@]+@[^\\s@]+")) {
            throw new IllegalArgumentException("連絡先メールを正しい形式で保存してください。");
        }
        if (blank(page.schoolName())) throw new IllegalArgumentException("学校名が未設定です。教職員にご相談ください。");
    }

    public static byte[] render(DocumentPage page, byte[] image) throws IOException {
        validate(page);
        BufferedImage photo = ResumePhotos.decode(image);
        try (var pdf = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            var sheet = new PDPage(PAPER);
            pdf.addPage(sheet);
            pdf.getDocumentInformation().setTitle(page.resume().title());
            var font = JapanesePdfFont.load(pdf);
            try (var stream = new PDPageContentStream(pdf, sheet)) {
                new ResumePdf(stream, font).draw(pdf, page, photo);
            }
            pdf.save(bytes);
            return bytes.toByteArray();
        }
    }

    public static String preview(byte[] bytes) throws IOException {
        try (var pdf = Loader.loadPDF(bytes); var png = new ByteArrayOutputStream()) {
            ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(0, 144), "png", png);
            return Base64.getEncoder().encodeToString(png.toByteArray());
        }
    }

    // 厚生労働省様式の見開き。座標は用紙の左上からポイント単位で指定する。
    private void draw(PDDocument pdf, DocumentPage page, BufferedImage photo) throws IOException {
        Resume r = page.resume();
        out.setStrokingColor(INK);
        text("履　歴　書", X, 95, 19);
        text(DATE.format(r.writtenOn()) + " 現在", X + 190, 95, 11);
        float scale = Math.min(85f / photo.getWidth(), 113f / photo.getHeight());
        float w = photo.getWidth() * scale, h = photo.getHeight() * scale;
        out.drawImage(LosslessFactory.createFromImage(pdf, photo), 482.5f - w / 2,
                PAPER.getHeight() - 134.5f - h / 2, w, h);
        box(X, 111, 327, 119);
        line(X, 135, X + 327, 135);
        line(X, 199, X + 327, 199);
        line(X + 250, 199, X + 250, 230);
        text("ふりがな", X + 6, 127, 9);
        block("ふりがな", r.nameKana(), X + 58, 127, 260, 10, 1);
        text("氏名", X + 6, 153, 10);
        block("氏名", r.fullName(), X + 58, 163, 260, 17, 2);
        if (r.birthDate() != null) {
            if (r.birthDate().isAfter(r.writtenOn())) throw new IllegalArgumentException("生年月日と記載日を確認してください。");
            int age = Period.between(r.birthDate(), r.writtenOn()).getYears();
            text(DATE.format(r.birthDate()) + " 生　（満 " + age + " 歳）", X + 26, 219, 11);
        }
        text("※ 性別", X + 255, 210, 8);
        block("性別", r.gender(), X + 260, 224, 62, 9, 1);

        box(X, 230, WIDTH, 126);
        line(X, 252, X + 360, 252);
        line(X + 360, 230, X + 360, 306);
        line(X, 306, X + WIDTH, 306);
        text("ふりがな", X + 6, 244, 9);
        block("住所ふりがな", r.addressKana(), X + 58, 244, 296, 9, 1);
        text("現住所　〒", X + 6, 266, 10);
        block("郵便番号", r.postalCode(), X + 64, 266, 280, 10, 1);
        block("住所", r.address(), X + 10, 283, 340, 11, 2);
        text("電話", X + 365, 244, 9);
        block("電話番号", r.phone(), X + 365, 268, 118, 10, 2);
        text("連絡先メール", X + 6, 320, 9);
        block("連絡先メール", r.email(), X + 10, 335, 468, 10, 2);

        List<Row> history = new ArrayList<>(), licenses = new ArrayList<>();
        for (String kind : List.of("EDUCATION", "WORK", "OTHER", "QUALIFICATION")) {
            List<Row> rows = kind.equals("QUALIFICATION") ? licenses : history;
            boolean first = true;
            for (var entry : r.entries()) {
                if (!kind.equals(entry.kind())) continue;
                if (first && rows == history) {
                    String heading = switch (kind) {
                        case "EDUCATION" -> "学歴";
                        case "WORK" -> "職歴";
                        default -> "その他";
                    };
                    rows.add(new Row(null, null, heading, 175));
                    first = false;
                }
                boolean continued = false;
                for (String value : wrap(entry.content(), WIDTH - 100, 11)) {
                    rows.add(new Row(continued ? null : entry.year(), continued ? null : entry.month(), value, 0));
                    continued = true;
                }
            }
        }
        if (!history.isEmpty()) history.add(new Row(null, null, "以上", 354));
        if (history.size() > 22 || licenses.size() > 6) throw new IllegalArgumentException(TOO_LARGE);
        table(X, 369, "学歴・職歴（各別にまとめて書く）", history, 0, 15);
        table(RIGHT, 78, "学歴・職歴（各別にまとめて書く）", history, 15, 7);
        table(RIGHT, 281, "免許・資格", licenses, 0, 6);

        box(RIGHT, 469, WIDTH, 172);
        text("志望の動機、特技、好きな学科、アピールポイントなど", RIGHT + 6, 485, 10);
        String body = blank(r.motivation()) ? "" : r.motivation();
        if (!blank(r.selfPr())) body += (body.isEmpty() ? "" : "\n") + "自己PR　" + r.selfPr();
        block("志望動機・自己PR", body, RIGHT + 10, 506, 468, 11, 9);
        box(RIGHT, 652, WIDTH, 125);
        text("本人希望記入欄（特に給料、職種、勤務時間、勤務地、その他についての希望などがあれば記入）",
                RIGHT + 6, 668, 9);
        block("本人希望", r.preferences(), RIGHT + 10, 689, 468, 11, 6);
        text("※「性別」欄の記載は任意です。未記載とすることも可能です。", X, 795, 9);
        block("学校名", page.schoolName(), RIGHT, 795, WIDTH - 130, 9, 2);
        text("出力日　" + DATE.format(page.today()), RIGHT + WIDTH - 119, 795, 9);
    }

    private record Row(Integer year, Integer month, String value, int indent) {}

    private void table(float x, float top, String title, List<Row> rows, int first, int count) throws IOException {
        float bottom = top + 22 + count * 25.7f;
        box(x, top, WIDTH, bottom - top);
        line(x + 55, top, x + 55, bottom);
        line(x + 83, top, x + 83, bottom);
        text("年", x + 22, top + 15, 10);
        text("月", x + 64, top + 15, 10);
        text(title, x + 285 - title.length() * 5, top + 15, 10);
        for (int i = 0; i < count; i++) {
            float y = top + 22 + i * 25.7f;
            line(x, y, x + WIDTH, y);
            if (first + i >= rows.size()) continue;
            Row row = rows.get(first + i);
            if (row.year() != null) text(row.year().toString(), x + 14, y + 17, 11);
            if (row.month() != null) text(row.month().toString(), x + 63, y + 17, 11);
            text(row.value(), x + 91 + row.indent(), y + 17, 11);
        }
    }

    private void block(String label, String value, float x, float y, float width, float size, int limit) throws IOException {
        List<String> lines = wrap(value, width, size);
        if (lines.size() > limit) throw new IllegalArgumentException(label + "が" + TOO_LARGE);
        for (int i = 0; i < lines.size(); i++) text(lines.get(i), x, y + i * (size + 4), size);
    }

    private void box(float x, float y, float width, float height) throws IOException {
        out.setLineWidth(1);
        out.addRect(x, PAPER.getHeight() - y - height, width, height);
        out.stroke();
    }

    private void line(float x, float y, float x2, float y2) throws IOException {
        out.setLineWidth(.45f);
        out.moveTo(x, PAPER.getHeight() - y);
        out.lineTo(x2, PAPER.getHeight() - y2);
        out.stroke();
    }

    private void text(String value, float x, float baseline, float size) throws IOException {
        if (blank(value)) return;
        out.saveGraphicsState();
        out.setNonStrokingColor(INK);
        out.setStrokingColor(INK);
        // 可変フォントの細いウェイトでも印刷時に文字の線が消えないようにする。
        out.setLineWidth(size * 0.022f);
        out.beginText();
        out.setRenderingMode(RenderingMode.FILL_STROKE);
        out.setFont(font, size);
        out.newLineAtOffset(x, PAPER.getHeight() - baseline);
        out.showText(value);
        out.endText();
        out.restoreGraphicsState();
    }

    private List<String> wrap(String value, float width, float size) throws IOException {
        if (blank(value)) return List.of("");
        List<String> lines = new ArrayList<>();
        for (String paragraph : value.replace("\t", "    ").split("\\R", -1)) {
            float used = 0;
            StringBuilder row = new StringBuilder();
            for (int i = 0; i < paragraph.length();) {
                int point = paragraph.codePointAt(i);
                i += Character.charCount(point);
                float advance;
                try {
                    advance = font.getStringWidth(Character.toString(point)) * size / 1000;
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("帳票用フォントで表示できない文字があります。入力内容を確認してください。");
                }
                if (used + advance > width) {
                    lines.add(row.toString());
                    row.setLength(0);
                    used = 0;
                }
                row.appendCodePoint(point);
                used += advance;
                if (lines.size() > 60) throw new IllegalArgumentException(TOO_LARGE);
            }
            lines.add(row.toString());
            if (lines.size() > 60) throw new IllegalArgumentException(TOO_LARGE);
        }
        return lines;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
