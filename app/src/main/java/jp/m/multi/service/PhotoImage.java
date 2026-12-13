package jp.m.multi.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** 学籍・履歴書で共有する画像検査。各用途のDB参照とファイルの保存先は分離する。 */
public final class PhotoImage {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final String LIMIT = "写真は5MB以内のJPEGまたはPNGで添付してください。";
    private PhotoImage() { }

    public static String mediaType(byte[] data) {
        if (data.length > MAX_BYTES || data.length < 8) throw new IllegalArgumentException(LIMIT);
        if ((data[0] & 255) == 255 && (data[1] & 255) == 216) return "image/jpeg";
        if ((data[0] & 255) == 137 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') return "image/png";
        throw new IllegalArgumentException(LIMIT);
    }

    /** 宣言された種類や拡張子に依存しない。大きな画像は縮小読み込みでメモリー消費を抑える。 */
    public static BufferedImage decode(byte[] data) {
        mediaType(data);
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IllegalArgumentException(LIMIT);
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                var param = reader.getDefaultReadParam();
                int step = Math.ceilDiv(Math.max(reader.getWidth(0), reader.getHeight(0)), 1200);
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException(LIMIT);
        }
    }
}
