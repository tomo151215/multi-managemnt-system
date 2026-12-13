package jp.m.multi.service.documents;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
    private static final PDRectangle PAPER = PDRectangle.A4;
    private static final float X = 36;
    private static final float WIDTH = PAPER.getWidth() - 2 * X;
    private static final float LABEL = 90;
    private static final Color INK = new Color(29, 44, 57);
    private static final Color TINT = new Color(238, 243, 247);
    private static final Color GRID = new Color(115, 133, 148);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu年M月d日");
    private static final String TOO_LARGE = "A4用紙1ページに収まりません。経歴や本文の長さ、改行を見直して保存してください。";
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

    private void draw(PDDocument pdf, DocumentPage page, BufferedImage photo) throws IOException {
        Resume r = page.resume();
        out.setLineWidth(0.45f);
        out.setStrokingColor(GRID);
        text("履 歴 書", X, 51, 22);
        text(DATE.format(r.writtenOn()) + " 現在", X + WIDTH - 124, 51, 10);

        float y = 68;
        float profileWidth = WIDTH - 102;
        float scale = Math.min(85f / photo.getWidth(), 113f / photo.getHeight());
        float w = photo.getWidth() * scale;
        float h = photo.getHeight() * scale;
        out.drawImage(LosslessFactory.createFromImage(pdf, photo), X + WIDTH - 42.5f - w / 2,
                PAPER.getHeight() - y - 56.5f - h / 2, w, h);
        y = row(y, "ふりがな", r.nameKana(), profileWidth, 9, 23);
        y = row(y, "氏名", r.fullName(), profileWidth, 16, 37);
        String birth = r.birthDate() == null ? "" : DATE.format(r.birthDate());
        y = row(y, "生年月日・性別", birth + (blank(r.gender()) ? "" : "　" + r.gender()), profileWidth, 10, 26);
        y = row(y, "電話番号", r.phone(), profileWidth, 10, 27);
        y = row(y, "郵便番号", r.postalCode(), WIDTH, 10, 24);
        y = row(y, "住所ふりがな", r.addressKana(), WIDTH, 9, 23);
        y = row(y, "住所", r.address(), WIDTH, 10, 26);
        y = row(y, "連絡先メール", r.email(), WIDTH, 10, 24) + 14;

        y = historyRow(y, "年", "月", "区分", "学歴・職歴・資格等", true);
        for (var entry : r.entries()) {
            String kind = switch (entry.kind()) {
                case "EDUCATION" -> "学歴";
                case "WORK" -> "職歴";
                case "QUALIFICATION" -> "資格";
                case "OTHER" -> "その他";
                default -> throw new IllegalArgumentException("経歴の区分を確認してください。");
            };
            y = historyRow(y, entry.year() == null ? "" : entry.year().toString(),
                    entry.month() == null ? "" : entry.month().toString(), kind, entry.content(), false);
        }

        List<String> school = wrap(page.schoolName(), WIDTH - 148, 9);
        float bottom = PAPER.getHeight() - 44 - school.size() * 13;
        String[] labels = {"志望動機", "自己PR", "本人希望"};
        String[] values = {r.motivation(), r.selfPr(), r.preferences()};
        float[] heights = new float[values.length];
        float spare = bottom - y - 14;
        for (int i = 0; i < values.length; i++) {
            heights[i] = 14 + wrap(values[i], WIDTH - LABEL - 16, 10).size() * 14;
            spare -= heights[i];
        }
        if (spare < 0) throw new IllegalArgumentException(TOO_LARGE);
        for (int i = r.entries().size(); i < 6 && spare >= 66; i++) {
            float next = historyRow(y, "", "", "", "", false);
            spare -= next - y;
            y = next;
        }
        y += 14;
        for (int i = 0; i < values.length; i++) {
            y = row(y, labels[i], values[i], WIDTH, 10, heights[i] + spare / values.length);
        }
        for (int i = 0; i < school.size(); i++) text(school.get(i), X, bottom + 20 + i * 13, 9);
        text("出力日　" + DATE.format(page.today()), X + WIDTH - 119, bottom + 20, 9);
    }

    private float row(float y, String label, String value, float width, float size, float minHeight) throws IOException {
        List<String> lines = wrap(value, width - LABEL - 16, size);
        float height = Math.max(minHeight, 10 + lines.size() * (size + 4));
        box(y, width, height, LABEL);
        divider(y, LABEL, height);
        text(label, X + 8, y + 16, 9);
        float start = y + (height - lines.size() * (size + 4)) / 2 + size + 1;
        if (height > 44) start = y + size + 7;
        for (int i = 0; i < lines.size(); i++) text(lines.get(i), X + LABEL + 8, start + i * (size + 4), size);
        return y + height;
    }

    private float historyRow(float y, String year, String month, String kind, String value, boolean heading)
            throws IOException {
        List<String> lines = wrap(value, WIDTH - 152, 10);
        float height = 10 + lines.size() * 14;
        box(y, WIDTH, height, heading ? WIDTH : 0);
        for (float column : new float[] {46, 78, 136}) divider(y, column, height);
        text(year, X + 8, y + 16, 10);
        text(month, X + 55, y + 16, 10);
        text(kind, X + 87, y + 16, 10);
        for (int i = 0; i < lines.size(); i++) text(lines.get(i), X + 144, y + 16 + i * 14, 10);
        return y + height;
    }

    private void box(float y, float width, float height, float tint) throws IOException {
        if (y + height > PAPER.getHeight() - 36) throw new IllegalArgumentException(TOO_LARGE);
        if (tint > 0) {
            out.setNonStrokingColor(TINT);
            out.addRect(X, PAPER.getHeight() - y - height, tint, height);
            out.fill();
        }
        out.addRect(X, PAPER.getHeight() - y - height, width, height);
        out.stroke();
    }

    private void divider(float y, float column, float height) throws IOException {
        out.moveTo(X + column, PAPER.getHeight() - y);
        out.lineTo(X + column, PAPER.getHeight() - y - height);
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
