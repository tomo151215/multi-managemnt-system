package jp.m.multi.service.timetable;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.timetable.DayChangeDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.DayChangePage;
import jp.m.multi.dto.timetable.DayChangePage.Edit;
import jp.m.multi.dto.timetable.DayChangePage.Slot;
import jp.m.multi.dto.timetable.TimetableFilter;

public final class DayChangeService {
    private final DataSource source;
    private final Clock clock;
    private final DayChangeDao dao = new DayChangeDao();

    public DayChangeService(DataSource source,Clock clock) {
        this.source=source;
        this.clock=clock;
    }

    private static void authorize(LoginUserDto actor,LocalDate date,long curriculum) {
        if (actor==null || actor.getAccountType()!=AccountType.STAFF) throw new SecurityException();
        if (curriculum<0 || date.isBefore(TimetableFilter.FIRST_DAY) || date.isAfter(TimetableFilter.LAST_DAY))
            throw new IllegalArgumentException("学校日と学期課程を確認してください。");
    }

    public DayChangePage load(LoginUserDto actor,LocalDate day,long curriculum) throws SQLException {
        LocalDate date=day==null ? LocalDate.now(clock) : day;
        authorize(actor,date,curriculum);
        try (Connection c=source.getConnection()) {
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                var page=dao.read(c,date,curriculum,false);
                c.commit();
                return page;
            } catch (RuntimeException | SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public void save(LoginUserDto actor,Edit edit) throws SQLException {
        authorize(actor,edit.date(),edit.curriculum());
        try {
            Jdbc.transaction(source,c -> {
                var page=dao.read(c,edit.date(),edit.curriculum(),true);
                var slot=validate(page,edit);
                dao.apply(c,page,slot,edit);
            });
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState()))
                throw new IllegalArgumentException("授業を変更できません。確定出欠、座席表の適用期間、教員・教室・生徒・座席の重複を確認してください。",e);
            if (e.getErrorCode()==1205 || "23000".equals(e.getSQLState()) || "40001".equals(e.getSQLState()))
                throw new IllegalArgumentException("配置の重複または同時更新を検出しました。時間割を確認してください。",e);
            throw e;
        }
    }

    static Slot validate(DayChangePage page,Edit edit) {
        if (!page.dayKind().equals("OPEN")) throw new IllegalArgumentException("開校日のみ変更できます。");
        if (page.curriculum()==0 || !page.revision().equals(edit.revision()) ||
                edit.slot()<0 || edit.slot()>=page.slots().size())
            throw new IllegalArgumentException("時間割または出欠が更新されました。内容を再確認してください。");
        Slot slot=page.slots().get(edit.slot());
        if (slot.locked()) throw new IllegalArgumentException("出欠記録のある授業は変更できません。");
        if (edit.display().equals("RESTORE")) {
            if (slot.changeId()==0) throw new IllegalArgumentException("元に戻せる変更がありません。");
        } else if (edit.display().equals("CANCEL")) {
            if (slot.original()==0 || slot.content()==0) throw new IllegalArgumentException("取消対象の元授業がありません。");
        } else {
            if (!Set.of("NORMAL","EXAM","EVENT").contains(edit.display()) ||
                    page.placements().stream().noneMatch(p -> p.id()==edit.content()))
                throw new IllegalArgumentException("同じ学期課程の配置と授業区分を選択してください。");
            if (edit.display().equals("EVENT")) {
                if ((edit.event()==0)==edit.eventName().isBlank()
                        || edit.eventName().codePointCount(0,edit.eventName().length())>180
                        || (edit.event()!=0 && page.events().stream().noneMatch(e -> e.id()==edit.event())))
                    throw new IllegalArgumentException("同じ日の行事を選ぶか、新しい行事名を180文字以内で入力してください。");
            } else if (edit.event()!=0 || !edit.eventName().isBlank()) {
                throw new IllegalArgumentException("行事を指定する場合は、授業区分に行事を選択してください。");
            }
        }
        return slot;
    }
}
