package jp.m.multi.service.academic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import jp.m.multi.service.documents.ResumePhotos;

/** 学籍写真は生徒ID付きの保存名、履歴書写真はDBで本人に結びつくキーだけを扱う。 */
final class RemovalPhotos {
    private static final String FILE = "[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}[.](?:jpg|png)";
    private record Entry(Path original,Path staged) {}
    private final List<Entry> entries=new ArrayList<>();
    private int moved;

    int collect(long student,String current,List<String> resumes,MessageDigest digest) throws IOException {
        var files=new TreeMap<String,Path>();
        Path studentRoot=StudentPhotos.root();
        Pattern own=Pattern.compile(student+"-"+FILE);
        if(current!=null && !current.isBlank() && !current.matches("demo/[0-9]+[.]jpg")
                && (!current.startsWith("records/") || !own.matcher(current.substring(8)).matches()))
            throw new IllegalArgumentException("移行前の学籍写真キーがあります。保存場所と所有者を先に確認してください。");
        if(!Files.notExists(studentRoot)) {
            try(var children=Files.newDirectoryStream(studentRoot,student+"-*")) {
                for(Path p:children) {
                    String name=p.getFileName().toString();
                    if(own.matcher(name).matches()) files.put("s/"+name,p);
                }
            }
        }
        for(String key:resumes) {
            if(key.matches("demo/[0-9]+[.]jpg")) continue;
            if(!key.matches(FILE)) throw new IllegalArgumentException("移行前の履歴書写真キーがあります。保存場所と所有者を先に確認してください。");
            Path p=ResumePhotos.directory().resolve(key);
            if(!Files.notExists(p,LinkOption.NOFOLLOW_LINKS)) files.put("r/"+key,p);
        }
        String suffix=".pending-"+student+"-"+UUID.randomUUID();
        for(var item:files.entrySet()) {
            Path path=item.getValue();
            var attr=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!attr.isRegularFile() || attr.isSymbolicLink()) throw new IOException("Unexpected photo type");
            digest.update((item.getKey()+"|"+attr.size()+"|"+attr.lastModifiedTime()).getBytes(StandardCharsets.UTF_8));
            entries.add(new Entry(path,path.resolveSibling(path.getFileName()+suffix)));
        }
        return entries.size();
    }

    void stage() throws IOException {
        for(Entry entry:entries) {
            Files.move(entry.original(),entry.staged(),StandardCopyOption.ATOMIC_MOVE);
            moved++;
        }
    }

    void restore() throws IOException {
        IOException failure=null;
        while(moved>0) {
            Entry item=entries.get(--moved);
            try { Files.move(item.staged(),item.original()); }
            catch(IOException e) { failure=e; }
        }
        if(failure!=null) throw failure;
    }

    int finish() {
        int remaining=0;
        for(var item:entries) {
            try { Files.deleteIfExists(item.staged()); }
            catch(IOException error) { remaining++; }
        }
        return remaining;
    }
}
