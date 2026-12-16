package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ConcurrentModificationException;
import javax.imageio.ImageIO;
import javax.sql.DataSource;
import jp.m.multi.dao.academic.StudentInfoDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import jp.m.multi.service.PhotoImage;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class StudentPhotosTest {
    @Test void failedUpdateDiscardsOnlyTheNewFileAndAmbiguousCommitKeepsIt(@TempDir Path root) throws Exception {
        String old = System.setProperty("mms.student.photos", root.toString());
        try {
            var db = mock(DataSource.class);
            var c = mock(Connection.class);
            var info = mock(StudentInfoDao.class);
            var service = new StudentInfoService(db, info, null, null, Clock.systemUTC());
            var staff = new LoginUserDto(1, 2, AccountType.STAFF, "", "", 1, "");
            var bytes = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", bytes));
            byte[] data = bytes.toByteArray();
            String original = StudentPhotos.store(7, data);
            when(db.getConnection()).thenReturn(c);
            when(info.updatePhoto(eq(c), eq(7L), eq(3L), anyString()))
                    .thenThrow(new SQLException("deadlock", "40001", 1213)).thenReturn(0, 1);
            for (int attempt = 0; attempt < 2; attempt++) {
                assertThrows(ConcurrentModificationException.class, () -> service.updatePhoto(staff, 7, 3, data));
                try (var files = Files.list(root)) { assertEquals(1, files.count()); }
                assertArrayEquals(data, StudentPhotos.read(7, original));
            }
            verify(c, times(2)).rollback();
            doThrow(new SQLException("unknown commit", "08006")).when(c).commit();
            assertThrows(SQLException.class, () -> service.updatePhoto(staff, 7, 3, data));
            try (var files = Files.list(root)) { assertEquals(2, files.count()); }
        } finally {
            if (old == null) System.clearProperty("mms.student.photos");
            else System.setProperty("mms.student.photos", old);
        }
    }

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
