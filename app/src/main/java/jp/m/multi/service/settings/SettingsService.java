package jp.m.multi.service.settings;

import java.sql.SQLException;
import java.util.List;
import java.time.LocalDate;
import jp.m.multi.dao.Jdbc;
import javax.sql.DataSource;
import jp.m.multi.dao.settings.SettingsDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.SchoolSettings.Page;

public final class SettingsService {
    private final DataSource source;
    private final SettingsDao dao = new SettingsDao();

    public SettingsService(DataSource source) { this.source = source; }

    public SetupService setup() { return new SetupService(source); }

    static void check(LoginUserDto user) {
        if (user == null || user.getAccountType() != AccountType.STAFF) throw new SecurityException();
    }

    public Page load(LoginUserDto user, String tab) throws SQLException {
        check(user);
        try (var c = source.getConnection()) {
            boolean curriculum="curriculum".equals(tab);
            return new Page(dao.school(c), "certificate".equals(tab) || curriculum ? dao.contacts(c) : List.of(),
                    dao.load(c,tab), curriculum ? dao.catalog(c) : null);
        }
    }

    static String time(String value) {
        if (value == null || !value.matches("(?:(?:[01][0-9]|2[0-3]):[0-5][0-9](?::[0-5][0-9])?|24:00(?::00)?)")) {
            throw new IllegalArgumentException("時刻を時:分または時:分:秒で入力してください。");
        }
        return value.length() == 5 ? value + ":00" : value;
    }

    public void saveSchool(LoginUserDto user, String name, String opens, String closes, long version)
            throws SQLException {
        check(user);
        if (name == null || name.isBlank() || name.strip().codePointCount(0, name.strip().length()) > 150)
            throw new IllegalArgumentException("学校名を150文字以内で入力してください。");
        String start = time(opens);
        String end = time(closes);
        if (start.compareTo(end) >= 0) throw new IllegalArgumentException("閉校時刻は開校時刻より後にしてください。");
        try (var c = source.getConnection()) {
            changed(dao.setSchool(c, name.strip(), start, end, version));
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) changed(0);
            if ("45000".equals(e.getSQLState()))
                throw new IllegalArgumentException("変更後の開校時間外に未来の予約があります。先に予約を調整してください。");
            throw e;
        }
    }

    public void saveContact(LoginUserDto user, Long staff, long version) throws SQLException {
        check(user);
        try (var c = source.getConnection()) {
            changed(dao.setContact(c, staff, version));
        }
    }

    private static void changed(int rows) {
        if (rows != 1) throw new IllegalArgumentException("設定または担当者の状態が変わりました。最新の内容を確認してください。");
    }

    public void newYear(LoginUserDto user,int year,LocalDate first,LocalDate mid,LocalDate next,LocalDate last)
            throws SQLException {
        check(user);
        validateDates(year,first,mid,next,last);
        try {
            Jdbc.transaction(source,c -> dao.academicYear(c,year,first,mid,next,last));
        } catch (SQLException e) {
            if (e.getErrorCode()==1062) throw new IllegalArgumentException("登録済みの年度です。");
            throw e;
        }
    }

    static void validateDates(int year,LocalDate first,LocalDate mid,LocalDate next,LocalDate last) {
        if (year<1000 || year>9998 || first.isBefore(LocalDate.of(year,4,1)) ||
                last.isAfter(LocalDate.of(year+1,3,31)) || first.isAfter(mid) || !mid.isBefore(next) || next.isAfter(last))
            throw new IllegalArgumentException("4月1日から翌年3月31日までの範囲で、前期と後期が重ならないように指定してください。");
    }

    public void register(LoginUserDto user,String tab,String name,String use) throws SQLException {
        check(user);
        boolean room = "classroom".equals(tab);
        if (name==null || name.isBlank() || name.codePointCount(0,name.length())>(room?120:200))
            throw new IllegalArgumentException("名称が空欄か、文字数が上限を超えています。");
        if (room && !"CLASS".equals(use) && !"SELECTION".equals(use))
            throw new IllegalArgumentException("教室の用途を選択してください。");
        try (var c = source.getConnection()) {
            if (room) dao.addRoom(c,name.strip(),use);
            else if ("certificate".equals(tab)) dao.addQualification(c,name.strip());
            else throw new IllegalArgumentException("設定項目が不正です。");
        }
    }

    public void homeroom(LoginUserDto user,long classroom,long staff,LocalDate start,long version,boolean replace) throws SQLException {
        check(user);
        if (start == null || start.getYear() < 1000 || start.getYear() > 9999)
            throw new IllegalArgumentException("交代日はクラスの年度内で指定してください。");
        try {
            Jdbc.transaction(source,c->dao.homeroom(c,classroom,staff,start,version,replace));
        } catch(SQLException ex) {
            if(ex.getErrorCode()==1062) throw new IllegalArgumentException("指定の交代日にはすでに担任が登録されています。");
            throw ex;
        }
    }

    public void academic(LoginUserDto user,String kind,String name,long parent,long target,int grade,String category)
            throws SQLException {
        check(user);
        if (kind==null) throw new IllegalArgumentException("登録する項目を選択してください。");
        int limit = switch (kind) {
            case "class" -> 100;
            case "department","course" -> 120;
            case "subject" -> 150;
            default -> 0;
        };
        if (limit>0 && (name==null || name.isBlank() || name.codePointCount(0,name.length())>limit))
            throw new IllegalArgumentException("名称と文字数を確認してください。");
        if (("class".equals(kind) && (parent<1000 || parent>9998))
                || ("program".equals(kind) && (grade<1 || grade>65535))
                || ("subject".equals(kind) && !"HR".equals(category) && !"SUBJECT".equals(category))
                || ("offering".equals(kind) && ((!"REQUIRED".equals(name) && !"ELECTIVE".equals(name))
                    || (!"both".equals(category) && !"first".equals(category) && !"second".equals(category)))))
            throw new IllegalArgumentException("年度・学年・種別を確認してください。");
        try {
            Jdbc.transaction(source,c -> dao.registerAcademic(c,kind,name==null?null:name.strip(),parent,target,grade,category));
        } catch (SQLException e) {
            switch (e.getErrorCode()) {
                case 1062 -> throw new IllegalArgumentException("年度・コース・学年の組み合わせ、または開講科目が重複しています。");
                case 1644,1216,1452,3819 -> throw new IllegalArgumentException("年度・課程の組み合わせと必選区分を確認してください。朝HRは必修です。");
                default -> throw e;
            }
        }
    }
}
