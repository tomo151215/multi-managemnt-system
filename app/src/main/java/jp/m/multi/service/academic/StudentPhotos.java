package jp.m.multi.service.academic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import jp.m.multi.service.PhotoImage;

/** DBに登録された学籍写真キーだけが参照可能。従来のWEB-INFのデモ画像と分ける。 */
public final class StudentPhotos {
    private StudentPhotos() {}

    static Path root() {
        String override=System.getProperty("mms.student.photos","").strip();
        if(!override.isEmpty()) return Path.of(override).toAbsolutePath().normalize();
        String config=System.getProperty("app.local.config","").strip();
        if(config.isEmpty()) throw new IllegalArgumentException("学籍写真の保存先が未設定です。");
        return Path.of(config).toAbsolutePath().getParent().resolve("student-photos");
    }

    static String store(long student,byte[] image) {
        PhotoImage.decode(image);
        String file=student+"-"+UUID.randomUUID()+(PhotoImage.mediaType(image).equals("image/png")?".png":".jpg");
        String key = "records/" + file;
        try {
            var stream = Files.newOutputStream(Files.createDirectories(root()).resolve(file), StandardOpenOption.CREATE_NEW);
            // CREATE_NEW が成功したファイルだけ、途中で書き込みに失敗したときに片付ける。
            try (stream) {
                stream.write(image);
            } catch (IOException failure) {
                discard(student, key, failure);
                throw failure;
            }
            return key;
        } catch(IOException ex) {
            throw new IllegalArgumentException("学籍写真の保存先を確認してください。");
        }
    }

    private static Path path(long student,String key) {
        if(key==null || student<=0 || !key.matches("records/"+student+"-[a-f0-9-]{36}[.](jpg|png)"))
            throw new IllegalArgumentException("学籍写真の参照先を確認してください。");
        return root().resolve(key.substring("records/".length()));
    }

    public static byte[] read(long student,String key) throws IOException {
        try(var stream=Files.newInputStream(path(student,key),LinkOption.NOFOLLOW_LINKS)) {
            byte[] data=stream.readNBytes(PhotoImage.MAX_BYTES+1);
            PhotoImage.mediaType(data);
            return data;
        }
    }

    static void discard(long student,String key,Throwable failure) {
        try { Files.deleteIfExists(path(student,key)); }
        catch(IOException ex) { failure.addSuppressed(ex); }
    }
}
