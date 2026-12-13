package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import jp.m.multi.service.PhotoImage;

class StudentPhotosTest {
    @Test void ownerAndPhotoKeyAreBound(@TempDir Path root) throws Exception {
        String old=System.getProperty("mms.student.photos");
        System.setProperty("mms.student.photos",root.toString());
        try {
            for(String type:new String[]{"jpg","png"}) {
                var bytes=new ByteArrayOutputStream();
                assertTrue(ImageIO.write(new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB),type,bytes));
                var data=bytes.toByteArray();
                String key=StudentPhotos.store(32,data);
                assertArrayEquals(data,StudentPhotos.read(32,key));
                assertThrows(IllegalArgumentException.class,()->StudentPhotos.read(31,key));
                assertThrows(IllegalArgumentException.class,()->StudentPhotos.read(32,"../"+key));
                StudentPhotos.discard(32,key,new Exception());
            }
            assertThrows(IllegalArgumentException.class,()->StudentPhotos.store(32,new byte[10]));
            assertThrows(IllegalArgumentException.class,()->StudentPhotos.store(32,new byte[PhotoImage.MAX_BYTES+1]));
        } finally {
            if(old==null) System.clearProperty("mms.student.photos");
            else System.setProperty("mms.student.photos",old);
        }
    }
}
