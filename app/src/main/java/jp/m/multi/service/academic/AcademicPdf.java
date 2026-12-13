package jp.m.multi.service.academic;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jp.m.multi.dao.academic.StudentAttendanceDao.PeriodTotal;
import jp.m.multi.dto.academic.AttendanceDto.Subject;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;

/** 要件 11.2。必要項目だけで構成する。フォント埋め込みと全ページの完成後にレスポンスへ渡す。 */
final class AcademicPdf {
    record Header(String school, String name, String number, LocalDate today, List<Membership> terms) { }
    record Attendance(Header header, LocalDate start, LocalDate end, String note,
            List<PeriodTotal> totals, Map<Integer, List<Subject>> forecasts) { }
    record Grades(Header header, int year, int term, List<GradeDto> marks) { }

    private static final Color INK = new Color(27, 46, 63);
    private static final Color ACCENT = new Color(15, 92, 94);
    private static final Color PALE = new Color(233, 243, 242);
    private static final Color RULE = new Color(202, 218, 219);
    private static final int LEFT = 39;
    private static final int WIDTH = 517;
    private static final String[] TERMS = {"年度一覧", "前期", "後期", "年間"};
    private final PDDocument document;
    private final PDType0Font font;
    private final Header header;
    private final String title;
    private PDPageContentStream page;
    private float y;

    private AcademicPdf(PDDocument document, Header header, String title) throws IOException {
        this.document = document;
        this.header = header;
        this.title = title;
        font = JapanesePdfFont.load(document);
    }

    static byte[] attendance(Attendance report) throws IOException {
        try (var doc = new PDDocument()) {
            var pdf = new AcademicPdf(doc, report.header(), "出席記録");
            pdf.start("対象期間　" + report.start() + " から " + report.end() + " まで");
            pdf.section("期間内の出席実績");
            pdf.paragraph("全員分が確定した授業のみ集計。試験・朝HRの出欠は件数に含め、コマ数には含めません。");
            int[] widths = {48, 147, 46, 46, 70, 40, 40, 40, 40};
            String[] labels = {"年度", "科目", "総コマ", "認定", "ペース", "遅刻", "早退", "欠席", "公欠"};
            pdf.tableHeader(widths, labels);
            for (PeriodTotal row : report.totals()) {
                String pace = row.total() == 0 ? "実績なし" : percent(BigDecimal.valueOf(100L * row.credited())
                        .divide(BigDecimal.valueOf(row.total()), 2, RoundingMode.HALF_UP));
                pdf.row(widths, labels, "" + row.year(), row.subject(), "" + row.total(), "" + row.credited(),
                        pace, "" + row.late(), "" + row.early(), "" + row.absent(), "" + row.excused());
            }
            if (report.totals().isEmpty()) pdf.paragraph("対象期間の履修はありません。");
            for (var entry : report.forecasts().entrySet()) {
                int year = entry.getKey();
                pdf.section(year + "年度の実績と年度末の概算予測　" + year + "/04/01 - " + (year + 1) + "/03/31");
                pdf.paragraph("基準は認定コマが総コマの3分の2以上。残り予測は週ごとの配置と残り授業週から算出します。");
                if (entry.getValue().isEmpty()) pdf.paragraph("集計対象の履修科目はありません。");
                for (Subject s : entry.getValue()) {
                    pdf.ensure(98);
                    pdf.y -= 5;
                    pdf.paragraph(s.name() + "　／　" + s.getOutlook(), 11, ACCENT);
                    pdf.paragraph("実施済み " + s.total() + " コマ　認定 " + s.credited() + " コマ　出席ペース "
                            + percent(s.getPace()) + "（" + s.getPaceLabel() + "）");
                    if (s.ready()) {
                        pdf.paragraph("残り予測 " + s.remaining() + " コマ　年度末総数 " + s.getEstimatedTotal()
                                + " コマ　必要認定 " + s.getRequired() + " コマ　残り必要 " + s.getStillRequired()
                                + " コマ（" + percent(s.getRequiredRate()) + "）");
                        pdf.paragraph("残り欠席可能 " + s.getAbsenceAllowance() + " コマ　同ペースの認定見込み "
                                + (s.getProjectedCredit() == null ? "算出対象外" : s.getProjectedCredit() + " コマ"));
                    } else {
                        pdf.paragraph("履修・週時間割・予測用授業週の設定が揃っていないため、概算は算出できません。");
                    }
                    for (var segment : s.segments()) {
                        pdf.paragraph(TERMS[segment.term()] + "　" + segment.start() + " - " + segment.end()
                                + "　週 " + segment.periodsPerWeek() + " コマ × 残り " + segment.teachingWeeks()
                                + " 週　登録 " + segment.registeredWeeks() + " / " + segment.expectedWeeks() + " 週");
                    }
                }
            }
            if (!report.note().isBlank()) {
                pdf.section("学校連絡事項");
                pdf.paragraph(report.note());
            }
            return pdf.finish();
        }
    }

    static byte[] grades(Grades report) throws IOException {
        try (var doc = new PDDocument()) {
            var pdf = new AcademicPdf(doc, report.header(), "成績記録");
            pdf.start(report.year() + "年度　" + TERMS[report.term()]);
            pdf.section("科目別評価点と年間評価");
            pdf.paragraph("年間評価は丸め前の平均で判定します。非公開の点数を含む教職員用の帳票です。");
            int[] widths = {154, 46, 144, 119, 54};
            String[] labels = {"科目", "学期", "評価点・公開状況", "年間平均点", "評価"};
            pdf.tableHeader(widths, labels);
            var annual = new LinkedHashMap<Long, GradeDto>();
            for (GradeDto g : report.marks()) if (g.period() == 3) annual.put(g.subjectId(), g);
            boolean empty = true;
            for (GradeDto g : report.marks()) {
                if (g.period() == 3 || report.term() != 0 && report.term() != g.period()) continue;
                GradeDto year = annual.get(g.subjectId());
                String points = g.score() == null ? "未入力" : g.score().stripTrailingZeros().toPlainString()
                        + ("PUBLIC".equals(g.state()) ? "　公開" : "　非公開");
                String mean = "INCOMPLETE".equals(year.state()) ? "設定未完了" : year.score() == null
                        ? "算出不可" : year.score().stripTrailingZeros().toPlainString()
                            + ("PRIVATE".equals(year.state()) ? "　非公開" : "");
                pdf.row(widths, labels, g.subject(), TERMS[g.period()], points, mean,
                        year.band() == null ? "-" : year.band().equals("D") ? "D 注意" : year.band());
                empty = false;
            }
            if (empty) pdf.paragraph("対象期間の評価対象科目はありません。");
            return pdf.finish();
        }
    }

    private static String percent(BigDecimal value) {
        return value == null ? "算出対象外" : value.toPlainString() + "%";
    }

    private void start(String range) throws IOException {
        newPage();
        paragraph(header.school(), 12, ACCENT);
        paragraph(header.name() + "　（学籍番号 " + header.number() + "）", 14, INK);
        paragraph(range, 11, INK);
        for (var m : header.terms()) {
            paragraph(m.year() + "年度 " + TERMS[m.term()] + "　" + m.department() + "　" + m.course()
                    + "　" + m.getClassLabel() + ("LEAVE".equals(m.status()) ? "　休学" : ""));
        }
    }

    private void newPage() throws IOException {
        if (page != null) page.close();
        var paper = new PDPage(PDRectangle.A4);
        document.addPage(paper);
        page = new PDPageContentStream(document, paper);
        text(title, LEFT, 781, 20, INK);
        text("出力日・集計基準日　" + header.today(), 396, 783, 10, INK);
        rectangle(768, 2, ACCENT);
        rectangle(46, 0.6f, RULE);
        text("学籍番号　" + header.number(), LEFT, 29, 9, INK);
        text("教職員用　／　" + document.getNumberOfPages(), 455, 29, 9, INK);
        y = 749;
    }

    private void section(String title) throws IOException {
        ensure(88);
        y -= 10;
        rectangle(y - 18, 25, PALE);
        text(title, LEFT + 7, y - 10, 12, ACCENT);
        y -= 34;
    }

    private void tableHeader(int[] widths, String[] labels) throws IOException {
        ensure(52);
        rectangle(y - 16, 22, ACCENT);
        int x = LEFT + 4;
        for (int i = 0; i < labels.length; i++) {
            text(labels[i], x, y - 8, 9, Color.WHITE);
            x += widths[i];
        }
        y -= 23;
    }

    private void row(int[] widths, String[] labels, String... values) throws IOException {
        List<List<String>> cells = new ArrayList<>();
        int lines = 1;
        for (int i = 0; i < values.length; i++) {
            var wrapped = wrap(values[i], widths[i] - 8, 9);
            cells.add(wrapped);
            lines = Math.max(lines, wrapped.size());
        }
        int height = lines * 13 + 9;
        if (y - height < 58) {
            newPage();
            tableHeader(widths, labels);
        }
        int x = LEFT + 4;
        for (int i = 0; i < cells.size(); i++) {
            int line = 0;
            for (var value : cells.get(i)) text(value, x, y - 7 - 13 * line++, 9, INK);
            x += widths[i];
        }
        y -= height;
        rectangle(y + 5, 0.5f, RULE);
    }

    private void paragraph(String text) throws IOException {
        paragraph(text, 10, INK);
    }

    private void paragraph(String text, int size, Color color) throws IOException {
        for (var line : wrap(text, WIDTH, size)) {
            ensure(size + 6);
            text(line, LEFT, y, size, color);
            y -= size + 6;
        }
    }

    private List<String> wrap(String text, int width, int size) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        float used = 0;
        for (int cp : text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ").codePoints().toArray()) {
            String glyph = Character.toString(cp);
            float advance = cp == '\n' ? 0 : font.getStringWidth(glyph) * size / 1000;
            if (cp == '\n' || used + advance > width) {
                lines.add(line.toString());
                line.setLength(0);
                used = 0;
                if (cp == '\n') continue;
            }
            line.append(glyph);
            used += advance;
        }
        lines.add(line.toString());
        return lines;
    }

    private void ensure(float height) throws IOException {
        if (y - height < 58) newPage();
    }

    private void rectangle(float baseline, float height, Color color) throws IOException {
        page.setNonStrokingColor(color);
        page.addRect(LEFT, baseline, WIDTH, height);
        page.fill();
    }

    private void text(String value, float x, float baseline, int size, Color color) throws IOException {
        // NotoSansJP-VF の既定ウェイトは細いので、縮小印刷でも線が消えないようにする。
        page.setLineWidth(size * 0.022f);
        page.setStrokingColor(color);
        page.beginText();
        page.setRenderingMode(RenderingMode.FILL_STROKE);
        page.setNonStrokingColor(color);
        page.setFont(font, size);
        page.newLineAtOffset(x, baseline);
        page.showText(value);
        page.endText();
    }

    private byte[] finish() throws IOException {
        page.close();
        var bytes = new ByteArrayOutputStream();
        document.save(bytes);
        return bytes.toByteArray();
    }
}
