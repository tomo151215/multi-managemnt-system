package jp.m.multi.service.settings;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.settings.MasterEditDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.MasterEditPage;
import jp.m.multi.dto.settings.MasterEditPage.Kind;

public final class MasterEditService {
    private final DataSource source;
    private final MasterEditDao dao;

    public MasterEditService(DataSource source) { this(source, new MasterEditDao()); }

    MasterEditService(DataSource source, MasterEditDao dao) {
        this.source = source;
        this.dao = dao;
    }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STAFF) throw new SecurityException();
    }

    public MasterEditPage load(LoginUserDto actor, Kind kind, String query, boolean newest) throws SQLException {
        requireStaff(actor);
        String search = query == null ? "" : query.strip();
        try (var c = source.getConnection()) {
            return new MasterEditPage(kind, dao.list(c, kind, search, newest),
                    kind == Kind.COURSE ? dao.departments(c) : List.of(), search, newest);
        }
    }

    public void save(LoginUserDto actor, Kind kind, long id, long version, String name, String value) throws SQLException {
        requireStaff(actor);
        if (id <= 0 || version < 0) throw new IllegalArgumentException("訂正する項目を選び直してください。");
        String title = name == null ? "" : name.strip();
        if (title.isEmpty() || title.codePointCount(0, title.length()) > kind.getLimit()) {
            throw new IllegalArgumentException(kind.getLabel() + "名は" + kind.getLimit() + "文字以内で入力してください。");
        }
        boolean valid = switch (kind) {
            case ROOM -> "CLASS".equals(value) || "SELECTION".equals(value);
            case SUBJECT -> "SUBJECT".equals(value) || "HR".equals(value);
            case COURSE -> {
                try {
                    yield Long.parseLong(value) > 0;
                } catch (NumberFormatException e) {
                    yield false;
                }
            }
            default -> value == null;
        };
        if (!valid) throw new IllegalArgumentException("所属学科、用途または科目区分の指定を確認してください。");
        try {
            Jdbc.transaction(source, c -> {
                var row = dao.lock(c, kind, id, version);
                if (row.readOnlyReason() != null) throw new IllegalArgumentException(row.readOnlyReason());
                if (row.fixedValueReason() != null && !Objects.equals(row.value(), value)) {
                    throw new IllegalArgumentException(row.fixedValueReason());
                }
                dao.save(c, kind, row, title, value);
            });
        } catch (SQLException e) {
            if (e.getErrorCode() == 1451 || e.getErrorCode() == 1452
                    || e.getErrorCode() == 1216 || e.getErrorCode() == 1217) {
                throw new IllegalArgumentException("参照先または利用状況が変わりました。最新の登録内容を確認してください。");
            }
            throw e;
        }
    }
}
