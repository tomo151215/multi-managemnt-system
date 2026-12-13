package jp.m.multi.service.academic;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import java.util.HexFormat;
import javax.sql.DataSource;
import jp.m.multi.dao.academic.RecordRemovalDao;
import jp.m.multi.dto.academic.RecordRemoval;
import jp.m.multi.dto.academic.RecordRemoval.Target;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;

public final class RecordRemovalService {
    private final DataSource source;
    private final Clock clock;
    private final RecordRemovalDao dao=new RecordRemovalDao();

    public RecordRemovalService(DataSource source,Clock clock) {
        this.source=source;
        this.clock=clock;
    }

    private static void authorize(LoginUserDto user) {
        if(user==null || user.getAccountType()!=AccountType.STAFF) throw new SecurityException();
    }

    static void eligible(Target target,LocalDate today) {
        if(target.exit()==null || target.exit().isAfter(today) || target.active())
            throw new IllegalArgumentException("卒業・退学日を迎え、アカウントを停止した生徒だけが対象です。");
    }

    private RecordRemoval examine(Connection c,long student,boolean lock,RemovalPhotos photos)
            throws SQLException,IOException {
        Target target=dao.target(c,student,lock);
        eligible(target,LocalDate.now(clock));
        MessageDigest digest;
        try { digest=MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        var items=dao.snapshot(c,target,digest,lock);
        int files=photos.collect(student,target.photoKey(),dao.photoKeys(c,student),digest);
        return new RecordRemoval(target,items,items.stream().mapToLong(RecordRemoval.Item::count).sum(),
                files,HexFormat.of().formatHex(digest.digest()));
    }

    public RecordRemoval preview(LoginUserDto actor,long student) throws SQLException,IOException {
        authorize(actor);
        try(var c=source.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setReadOnly(true);
            c.setAutoCommit(false);
            try {
                return examine(c,student,false,new RemovalPhotos());
            } finally { c.rollback(); }
        }
    }

    public int remove(LoginUserDto actor,long student,String revision,String number,boolean confirmed)
            throws SQLException,IOException {
        authorize(actor);
        if(!confirmed || revision==null || number==null || number.isBlank())
            throw new IllegalArgumentException("学籍番号を入力し、対象と件数の確認欄を選択してください。");
        RemovalPhotos photos=new RemovalPhotos();
        try(Connection c=source.getConnection()) {
            // 子行を検査中に対象の追加が起きないよう、親行・対象範囲を同じトランザクションでロック。
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                RecordRemoval current=examine(c,student,true,photos);
                if(!current.revision().equals(revision))
                    throw new ConcurrentModificationException("確認後に記録が更新されました。対象と件数を再確認してください。");
                if(!current.target().number().equals(number.strip()))
                    throw new IllegalArgumentException("本人の学籍番号と一致しません。");
                dao.remove(c,current.target(),current.items());
                photos.stage();
            } catch(SQLException | RuntimeException | IOException failure) {
                try { c.rollback(); }
                finally { photos.restore(); }
                throw failure;
            }
            // コミット成否が不明な場合は写真を消さず、DBの状態を確認できるよう隔離を維持する。
            c.commit();
        } catch(SQLException ex) {
            if(ex.getErrorCode()==1451 || ex.getErrorCode()==1217 || ex.getErrorCode()==1213
                    || ex.getErrorCode()==1205 || ex.getErrorCode()==1644)
                throw new ConcurrentModificationException("他の記録から参照されているか、同時更新がありました。削除を取り消しました。");
            throw ex;
        }
        return photos.finish();
    }
}
