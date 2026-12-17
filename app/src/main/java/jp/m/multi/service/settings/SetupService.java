package jp.m.multi.service.settings;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.settings.SettingsDao;
import jp.m.multi.dao.settings.SetupDao;
import jp.m.multi.dao.timetable.WeeklyDao;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.SchoolSettings.Option;
import jp.m.multi.dto.settings.Setup.*;

public final class SetupService {
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final String STALE = "設定が変更されました。最新の内容で年度セットアップをやり直してください。";
    private final DataSource source;
    private final SettingsDao settings = new SettingsDao();
    private final SetupDao dao = new SetupDao();

    SetupService(DataSource source) { this.source = source; }

    public Page load(LoginUserDto actor) throws SQLException {
        SettingsService.check(actor);
        try (var c=source.getConnection()) {
            return prepare(dao.reference(c),LocalDate.now(TOKYO));
        }
    }

    public List<Term> terms(LoginUserDto actor) throws SQLException {
        SettingsService.check(actor);
        try (var c=source.getConnection()) {
            return dao.terms(c);
        }
    }

    public Progress progress(LoginUserDto actor,int year) throws SQLException {
        SettingsService.check(actor);
        try (var c=source.getConnection()) {
            return dao.progress(c,year);
        }
    }

    static Page prepare(Reference ref,LocalDate today) {
        int firstYear = Math.max(ref.latestYear(),today.minusMonths(3).getYear())+1;
        if (firstYear>9998) throw new IllegalArgumentException("登録可能な年度の上限に達しています。");
        var years = IntStream.rangeClosed(firstYear,Math.min(firstYear+5,9998)).boxed().toList();
        return new Page(ref,revision(ref),dates(ref.dates(),firstYear),years);
    }

    static Dates dates(Dates previous,int year) {
        if (previous==null)
            return new Dates(year,LocalDate.of(year,4,1),LocalDate.of(year,9,30),
                    LocalDate.of(year,10,1),LocalDate.of(year+1,3,31));
        int delta = year-previous.year();
        // うるう日を含む場合は月末に丸め、境界が重なる場合は利用者に再指定させる。
        return new Dates(year,previous.first().plusYears(delta),previous.mid().plusYears(delta),
                previous.next().plusYears(delta),previous.last().plusYears(delta));
    }

    private static String revision(Reference reference) {
        try {
            byte[] data = reference.toString().getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public void save(LoginUserDto actor,Request form) throws SQLException {
        SettingsService.check(actor);
        try {
            Jdbc.transaction(source,c -> {
                // 一覧からの再照合とコピーが同じデータを参照するように、対象変更と追加の両方を排他する。
                c.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
                var page=prepare(dao.reference(c),LocalDate.now(TOKYO));
                validate(page,form);
                register(c,page.reference(),form);
            });
        } catch (SQLException e) {
            switch (e.getErrorCode()) {
                case 1062 -> throw new IllegalArgumentException("年度・コース・学年の組み合わせ、または開講科目が重複しています。");
                case 1205,1213,1452 -> throw new IllegalArgumentException(STALE);
                case 1644,3819 -> throw new IllegalArgumentException("学校の予約、学期、開講計画と時限の重複を確認してください。");
                default -> throw e;
            }
        }
    }

    private static String label(String value,int limit) {
        if (value==null || value.isBlank() || value.codePointCount(0,value.length())>limit)
            throw new IllegalArgumentException("名称が空欄か、文字数が上限を超えています。");
        return value.strip();
    }

    private static void checkOption(List<Option> options,long id) {
        if (options.stream().noneMatch(item -> item.id()==id)) throw new IllegalArgumentException(STALE);
    }

    static void validate(Page page,Request form) {
        if (!page.revision().equals(form.revision())) throw new IllegalArgumentException(STALE);
        Dates d=form.dates();
        if (!page.years().contains(d.year())) throw new IllegalArgumentException("年度を選択してください。");
        SettingsService.validateDates(d.year(),d.first(),d.mid(),d.next(),d.last());
        label(form.name(),150);
        if (SettingsService.time(form.opens()).compareTo(SettingsService.time(form.closes()))>=0)
            throw new IllegalArgumentException("閉校時刻は開校時刻より後にしてください。");
        Reference ref=page.reference();
        Set<Long> ids=new HashSet<>();
        Set<String> names=new HashSet<>();
        for (var selected:form.groups()) {
            if (!ids.add(selected.id())) throw new IllegalArgumentException(STALE);
            Group group=ref.groups().stream().filter(g->g.id()==selected.id()).findFirst()
                    .orElseThrow(()->new IllegalArgumentException(STALE));
            if (!names.add(label(selected.name(),100))) throw new IllegalArgumentException("クラス名が重複しています。");
            checkOption(ref.staff(),selected.teacher());
            if (!group.programs().stream().map(Program::id).toList().containsAll(selected.programs()))
                throw new IllegalArgumentException(STALE);
        }
        Extra extra=form.extra();
        if (extra!=null) {
            if (!names.add(label(extra.name(),100))) throw new IllegalArgumentException("クラス名が重複しています。");
            checkOption(ref.staff(),extra.teacher());
            if (extra.grade()<1 || extra.grade()>65535) throw new IllegalArgumentException("年度・学年・種別を確認してください。");
            if (extra.course()==0) {
                label(extra.newCourse(),120);
                if (extra.department()==0) label(extra.newDepartment(),120);
                else checkOption(ref.departments(),extra.department());
            } else checkOption(ref.courses(),extra.course());
            if (extra.subject()>0) checkOption(ref.subjects(),extra.subject());
            else if (extra.subject()==0) label(extra.newSubject(),150);
            else if (extra.subject()!=-1) throw new IllegalArgumentException(STALE);
            if (extra.subject()!=-1 && !(Set.of("both","first","second").contains(extra.terms())
                    && Set.of("REQUIRED","ELECTIVE").contains(extra.requirement())))
                throw new IllegalArgumentException("年度・学年・種別を確認してください。");
        }
        if (!form.room().isBlank()) {
            String room=label(form.room(),120);
            if (ref.rooms().stream().anyMatch(r->r.name().equals(room)))
                throw new IllegalArgumentException("教室名が重複しています。");
        }
        if (!form.periods().isEmpty() && !ref.periods().isEmpty()) throw new IllegalArgumentException(STALE);
        String end="00:00:00";
        int previous=-1;
        for (var p:form.periods()) {
            label(p.name(),80);
            String start=SettingsService.time(p.start());
            if (p.number()<=previous || p.number()>65535 || start.compareTo(end)<0 ||
                    start.compareTo(SettingsService.time(p.end()))>=0)
                throw new IllegalArgumentException("時限番号・時限名・開始終了時刻と将来の適用開始日を確認してください。");
            end=SettingsService.time(p.end());
            previous=p.number();
        }
    }

    private void register(Connection c,Reference ref,Request form) throws SQLException {
        Dates d=form.dates();
        var school=ref.school();
        String start=SettingsService.time(form.opens()), end=SettingsService.time(form.closes());
        if (school==null || !school.name().equals(form.name().strip()) || !school.opens().equals(start)
                || !school.closes().equals(end)) {
            if (settings.setSchool(c,form.name().strip(),start,end,school==null?-1:school.version())!=1)
                throw new IllegalArgumentException(STALE);
        }
        settings.academicYear(c,d.year(),d.first(),d.mid(),d.next(),d.last());
        for (var selected:form.groups()) {
            settings.registerAcademic(c,"class",selected.name().strip(),d.year(),selected.teacher(),0,null);
            long groupId=dao.lastId(c);
            var group=ref.groups().stream().filter(g->g.id()==selected.id()).findFirst().orElseThrow();
            for (var old:group.programs()) {
                if (selected.programs().contains(old.id())) {
                    long id=dao.program(c,groupId,old.course(),old.grade());
                    dao.copyOfferings(c,old,id);
                }
            }
        }
        if (form.extra()!=null) createGroup(c,d.year(),form.extra());
        if (!form.room().isBlank()) settings.addRoom(c,label(form.room(),120),"CLASS");
        var weekly = new WeeklyDao();
        for (var p:form.periods())
            weekly.period(c,p.number(),p.name().strip(),SettingsService.time(p.start()),SettingsService.time(p.end()),
                    LocalDate.of(d.year(),4,1));
    }

    private void createGroup(Connection c,int year,Extra extra) throws SQLException {
        settings.registerAcademic(c,"class",extra.name().strip(),year,extra.teacher(),0,null);
        long group=dao.lastId(c);
        long course=extra.course();
        if (course==0) {
            long department=extra.department();
            if (department==0) {
                settings.registerAcademic(c,"department",extra.newDepartment().strip(),0,0,0,null);
                department=dao.lastId(c);
            }
            settings.registerAcademic(c,"course",extra.newCourse().strip(),department,0,0,null);
            course=dao.lastId(c);
        }
        long program=dao.program(c,group,course,extra.grade());
        settings.registerAcademic(c,"offering","REQUIRED",program,dao.homeroomSubject(c),0,"both");
        long subject=extra.subject();
        if (subject==-1) return;
        if (subject==0) {
            settings.registerAcademic(c,"subject",extra.newSubject().strip(),0,0,0,"SUBJECT");
            subject=dao.lastId(c);
        }
        settings.registerAcademic(c,"offering",extra.requirement(),program,subject,0,extra.terms());
    }
}
