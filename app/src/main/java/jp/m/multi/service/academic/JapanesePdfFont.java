package jp.m.multi.service.academic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** サーバー側で埋め込み可能な日本語 TrueType フォントを指定する。利用者入力はパスに使わない。 */
public final class JapanesePdfFont {
    private JapanesePdfFont() { }

    public static PDType0Font load(PDDocument document) throws IOException {
        String configured = System.getProperty("mms.pdf.font", "").strip();
        var options = configured.isEmpty() ? List.of("C:/Windows/Fonts/NotoSansJP-VF.ttf",
                "/usr/share/fonts/opentype/ipafont-gothic/ipag.ttf", "/usr/share/fonts/truetype/fonts-japanese-gothic.ttf")
                : List.of(configured);
        try {
            for (String option : options) {
                Path path = Path.of(option);
                if (!Files.isRegularFile(path) || !Files.isReadable(path)) continue;
                PDType0Font font = PDType0Font.load(document, path.toFile());
                font.encode("生徒氏名 学籍番号 出席 成績 履歴書");
                return font;
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("日本語フォントを読み込めません。サーバーの帳票用フォントを確認してください。");
        }
        throw new IllegalStateException("帳票用の日本語フォントがありません。サーバーの mms.pdf.font に日本語の TrueType フォントを設定してください。");
    }
}
