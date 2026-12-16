package jp.m.multi.service.documents;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.function.Function;
import jp.m.multi.service.PhotoImage;
import static jp.m.multi.service.PhotoImage.mediaType;
import jp.m.multi.dto.documents.DocumentPage.Photo;

public final class ResumePhotos {
    public static final int MAX_BYTES = PhotoImage.MAX_BYTES;
    public static final String LIMIT = PhotoImage.LIMIT;
    private static final String UNAVAILABLE = "履歴書の写真を読み込めません。写真を選び直して保存してください。";
    private ResumePhotos() { }

    public static Path directory() {
        String override = System.getProperty("mms.resume.photos", "").strip();
        try {
            if (!override.isEmpty()) return Path.of(override).toAbsolutePath().normalize();
            String config = System.getProperty("app.local.config", "");
            if (!config.isBlank()) {
                var parent=Path.of(config).toAbsolutePath().normalize().getParent();
                if (parent!=null) return parent.resolve("resume-photos");
            }
        } catch (InvalidPathException ignored) {
            // 設定値を含む例外文を画面に返さない。
        }
        throw new IllegalArgumentException("履歴書写真の保存先を確認できません。教職員にご相談ください。");
    }

    static Photo store(byte[] data) {
        String type = mediaType(data);
        decode(data);
        String key = UUID.randomUUID() + ("image/jpeg".equals(type) ? ".jpg" : ".png");
        try {
            Path target = Files.createDirectories(directory()).resolve(key);
            var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW);
            try (output) {
                output.write(data);
            } catch (IOException failure) {
                // CREATE_NEW 成功後だけ、書きかけの個人写真を取り除く。
                try { Files.deleteIfExists(target); } catch (IOException cleanup) { failure.addSuppressed(cleanup); }
                throw failure;
            }
            return new Photo(key, type, data.length);
        } catch (IOException e) {
            throw new IllegalArgumentException("写真を保存できません。保存先の設定をご確認ください。");
        }
    }

    static void discard(Photo photo, Throwable failure) {
        try {
            Files.deleteIfExists(directory().resolve(photo.key()));
        } catch (IOException | IllegalArgumentException cleanup) {
            failure.addSuppressed(cleanup);
        }
    }

    /** 所有者を含むDBの複合キーで取得済みの写真だけを受け付ける。 */
    public static byte[] read(Photo photo, Function<String, InputStream> resource) {
        if (photo == null || photo.key()==null || photo.bytes() < 1 || photo.bytes() > MAX_BYTES)
            throw new IllegalArgumentException(UNAVAILABLE);
        String key = photo.key();
        try {
            InputStream file;
            if (key.matches("demo/[0-9]+[.]jpg")) {
                file = resource.apply("/WEB-INF/student-photos/" + key);
            } else if (key.matches("[a-f0-9-]{36}[.](jpg|png)")) {
                file = Files.newInputStream(directory().resolve(key), LinkOption.NOFOLLOW_LINKS);
            } else {
                throw new IllegalArgumentException(UNAVAILABLE);
            }
            try (InputStream input = file) {
                if (input == null) throw new IllegalArgumentException(UNAVAILABLE);
                byte[] data = input.readNBytes(MAX_BYTES + 1);
                if (data.length != photo.bytes() || !mediaType(data).equals(photo.mediaType())) {
                    throw new IllegalArgumentException(UNAVAILABLE);
                }
                return data;
            }
        } catch (IOException e) {
            throw new IllegalArgumentException(UNAVAILABLE);
        }
    }

    static BufferedImage decode(byte[] data) {
        return PhotoImage.decode(data);
    }
}
