package jp.m.multi.service.timetable;

import java.sql.SQLException;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.settings.SettingsDao;
import jp.m.multi.dao.timetable.WeeklyDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.dto.timetable.WeeklyPage;
import jp.m.multi.dto.timetable.WeeklyPage.*;

public final class WeeklyService {
    private final DataSource source;
    private final Clock clock;
    private final WeeklyDao dao = new WeeklyDao();

    public WeeklyService(DataSource source,Clock clock) {
        this.source=source;
        this.clock=clock;
    }

    static List<LocalDate> mondays(Template w) {
        var dates=new ArrayList<LocalDate>();
        LocalDate monday=w.start().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        while (!monday.plusDays(6).isAfter(w.end())) {
            dates.add(monday);
            monday=monday.plusWeeks(1);
        }
        return dates;
    }

    private static void authorize(LoginUserDto actor) {
        if(actor==null || actor.getAccountType()!=AccountType.STAFF) throw new SecurityException();
    }

    private static Template find(List<Template> versions,long id) {
        return versions.stream().filter(w->w.id()==id).findFirst()
                .orElseThrow(()->new IllegalArgumentException("対象の週時間割版を選択してください。"));
    }

    public WeeklyPage read(LoginUserDto actor,long tc,long id) throws SQLException {
        authorize(actor);
        try(var c=source.getConnection()) {
            LocalDate tomorrow=LocalDate.now(clock).plusDays(1);
            var terms=dao.terms(c);
            Term term=tc==0?null:terms.stream().filter(t->t.id()==tc).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("年度と学期課程を選択してください。"));
            var versions=tc==0?List.<Template>of():dao.templates(c,tc);
            Template w=id==0?null:find(versions,id);
            if(w==null) return new WeeklyPage(tomorrow,terms,term,versions,null,List.of(),List.of(),
                    List.of(),List.of(),List.of(),List.of(),List.of());
            var weeks=dao.weeks(c,id);
            return new WeeklyPage(tomorrow,terms,term,versions,w,dao.slots(c,id),dao.options(c,"periods",id),
                    dao.options(c,"subjects",tc),new SettingsDao().contacts(c),dao.rooms(c),dao.options(c,"layouts",tc),
                    mondays(w).stream().map(d->new Week(d,weeks.get(d))).toList());
        }
    }

    public void period(LoginUserDto actor,int number,String name,String from,String until,LocalDate start) throws SQLException {
        authorize(actor);
        String time="(?:[01][0-9]|2[0-3]):[0-5][0-9](?::[0-5][0-9])?";
        if(number<0 || number>65535 || name==null || name.isBlank() || name.codePointCount(0,name.length())>80
                || from==null || !from.matches(time) || until==null || !(until.matches(time)||until.matches("24:00(:00)?"))
                || (from.length()==5?from+":00":from).compareTo(until.length()==5?until+":00":until)>=0
                || start==null || !start.isAfter(LocalDate.now(clock)) || start.isAfter(TimetableFilter.LAST_DAY))
            throw new IllegalArgumentException("時限番号・時限名・開始終了時刻と将来の適用開始日を確認してください。");
        try {
            Jdbc.transaction(source,c->dao.period(c,number,name.strip(),from,until,start));
        } catch(SQLException ex) {
            throw failure(ex);
        }
    }

    public static boolean needsReview(String operation) {
        return operation!=null && Set.of("split","place","edit","remove").contains(operation);
    }

    static void validate(Edit e, Template w, LocalDate today) {
        if(w==null || !needsReview(e.operation()) || e.template()!=w.id())
            throw new IllegalArgumentException("週時間割版と操作を選択してください。");
        if("split".equals(e.operation())) {
            if(e.start()==null || !e.start().isAfter(today) || !e.start().isAfter(w.start())
                    || !w.end().equals(e.end()) || w.end().isBefore(e.start()) || e.remove()!=0)
                throw new IllegalArgumentException("版の適用期間内で将来の変更日を指定してください。");
            return;
        }
        if(!w.start().isAfter(today))
            throw new IllegalArgumentException("開始済みの配置は変更できません。将来の版に分けてください。");
        if(("place".equals(e.operation()) ? e.remove()!=0 : e.remove()<1))
            throw new IllegalArgumentException("変更する配置を選択してください。");
        if(!"remove".equals(e.operation()) && (e.day()<1 || e.day()>5 || e.period()<1 || e.offering()<1
                || e.staff()<1 || e.room()<1 || (e.layout()!=null && e.layout()<1)))
            throw new IllegalArgumentException("曜日・時限・科目・教員・教室を指定してください。");
    }

    public Review preview(LoginUserDto actor,Edit e) throws SQLException {
        authorize(actor);
        try(var c=source.getConnection()) {
            c.setReadOnly(true);
            c.setTransactionIsolation(java.sql.Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                if (dao.terms(c).stream().noneMatch(t->t.id()==e.term() && t.version()==e.version()))
                    throw new IllegalArgumentException("課程が変更されました。最新の内容を確認してください。");
                Template w=find(dao.templates(c,e.term()),e.template());
                validate(e,w,LocalDate.now(clock));
                var result=dao.review(c,e,w,false);
                c.commit();
                return result;
            } catch(SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    public long save(LoginUserDto actor,Edit e) throws SQLException {
        return save(actor,e,null);
    }

    public long confirm(LoginUserDto actor,Review review) throws SQLException {
        authorize(actor);
        if(review==null || !needsReview(review.edit().operation()))
            throw new IllegalArgumentException("変更内容をもう一度確認してください。");
        return save(actor,review.edit(),review);
    }

    private long save(LoginUserDto actor,Edit e,Review reviewed) throws SQLException {
        authorize(actor);
        LocalDate today=LocalDate.now(clock);
        if(e.operation()==null || e.term()<1 || e.version()<0) throw new IllegalArgumentException("登録対象を選択してください。");
        if ("new".equals(e.operation()) && (e.start()==null || e.end()==null || !e.start().isAfter(today)
                || e.end().isBefore(e.start()) || e.end().isAfter(TimetableFilter.LAST_DAY) || e.template()!=0))
            throw new IllegalArgumentException("学期内で、将来の適用期間を指定してください。");
        if(needsReview(e.operation()) && reviewed==null)
            throw new IllegalArgumentException("変更する期間と授業・名簿の件数を確認してください。");
        try(var c=source.getConnection()) {
            c.setAutoCommit(false);
            try {
                dao.lock(c,e);
                Template w=e.template()==0?null:find(dao.templates(c,e.term()),e.template());
                long id=e.template();
                long placement=0;
                if (reviewed!=null) {
                    validate(e,w,LocalDate.now(clock));
                    if(!reviewed.equals(dao.review(c,e,w,true)))
                        throw new IllegalArgumentException("確認後に配置・日程・名簿が変更されました。再確認してください。");
                    dao.clear(c,reviewed);
                }
                switch(e.operation()) {
                    case "complete" -> {
                        var versions=dao.templates(c,e.term());
                        for(var v:versions) {
                            var weeks=dao.weeks(c,v.id());
                            if(mondays(v).stream().anyMatch(d->d.isAfter(today) && !weeks.containsKey(d)))
                                throw new IllegalArgumentException("各版の予測用授業週を設定してください。");
                        }
                        dao.complete(c,e.term(),versions);
                        c.commit();
                        return id;
                    }
                    case "new","split" -> {
                        var previous=w==null?Map.<LocalDate,Boolean>of():dao.weeks(c,w.id());
                        id=dao.create(c,e,w);
                        for(var d:mondays(new Template(id,e.start(),e.end())))
                            if(previous.containsKey(d)) dao.forecast(c,id,d,previous.get(d));
                    }
                    case "place","edit","remove" -> placement=dao.place(c,e,w);
                    case "weeks" -> {
                        if(w==null) throw new IllegalArgumentException("週時間割版が未指定です。");
                        var valid=mondays(w).stream().filter(d->d.isAfter(today)).toList();
                        if(valid.isEmpty() || !valid.containsAll(e.holidays()) || new HashSet<>(e.holidays()).size()!=e.holidays().size())
                            throw new IllegalArgumentException("将来の完全な週を指定してください。");
                        for(var d:valid) dao.forecast(c,id,d,!e.holidays().contains(d));
                    }
                    default -> throw new IllegalArgumentException("操作を選択してください。");
                }
                dao.check(c,id);
                if(reviewed!=null) dao.regenerate(c,reviewed,id,placement);
                if(!e.operation().equals("weeks")) dao.markPending(c,e.term());
                c.commit();
                return id;
            } catch(SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch(SQLException ex) {
            throw failure(ex);
        }
    }

    static SQLException failure(SQLException ex) {
        switch(ex.getErrorCode()) {
            case 1644 -> throw new IllegalArgumentException(
                    "時間割の適用期間、時限、教員・教室・生徒・座席の重複と確定済みの出欠を確認してください。",ex);
            case 1062 -> throw new IllegalArgumentException("同じ期間・配置が登録済みです。");
            case 1205,1213 -> throw new IllegalArgumentException("同時に更新されました。再読み込みして確認してください。");
            case 1216,1217,1451,1452,3819 -> throw new IllegalArgumentException("課程・時限・座席表の組合せと使用中の授業を確認してください。");
            default -> { return ex; }
        }
    }
}
