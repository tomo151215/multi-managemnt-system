package jp.m.multi.service.grades;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.TreeSet;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.academic.JdbcStudentInfoDao;
import jp.m.multi.dao.grades.GradeDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.grades.GradeEdit;
import jp.m.multi.dto.grades.GradePage;
import jp.m.multi.dto.grades.GradeSearch;

public final class GradeService {
    private final DataSource db;
    private final Clock clock;
    private final GradeDao grades;

    public GradeService(DataSource db, Clock clock) {
        this(db, clock, new GradeDao());
    }

    GradeService(DataSource db, Clock clock, GradeDao grades) {
        this.db = db;
        this.clock = clock;
        this.grades = grades;
    }

    public int currentYear() {
        return LocalDate.now(clock).minusMonths(3).getYear();
    }

    public GradePage load(LoginUserDto actor, GradeSearch filter) throws SQLException {
        requireStaff(actor);
        try (Connection c = db.getConnection()) {
            c.setReadOnly(true);
            var years = new TreeSet<Integer>(Comparator.reverseOrder());
            years.add(currentYear());
            years.addAll(new JdbcStudentInfoDao().schoolYears(c));
            if (!years.contains(filter.year())) throw new IllegalArgumentException("登録済みの年度を選択してください。");
            var rows = grades.search(c, actor.getProfileId(), filter);
            boolean more = rows.size() > GradeSearch.PAGE_SIZE;
            if (more) rows = rows.subList(0, GradeSearch.PAGE_SIZE);
            return new GradePage(List.copyOf(years), List.copyOf(rows), more);
        }
    }

    public void save(LoginUserDto actor, GradeEdit edit) throws SQLException {
        requireStaff(actor);
        try {
            Jdbc.transaction(db, c -> {
                if (!grades.lockEnrollment(c, edit)) {
                    throw new IllegalArgumentException("指定の年度・学期に評価対象の履修がありません。");
                }
                if (!grades.save(c, edit, LocalDateTime.now(clock))) {
                    throw new ConcurrentModificationException("ほかの操作で成績が更新されました。最新の点数と公開状況を確認してください。");
                }
            });
        } catch (SQLException e) {
            if (e.getErrorCode() == 1205 || e.getErrorCode() == 1213) {
                throw new ConcurrentModificationException("成績の保存が競合しました。履修と最新の点数・公開状況を確認してください。", e);
            }
            throw e;
        }
    }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STAFF) {
            throw new SecurityException("教職員のみ成績を管理できます。");
        }
    }
}
