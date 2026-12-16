package jp.m.multi.service.settings;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.settings.AcademicPlanDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AcademicPlan;
import jp.m.multi.dto.settings.AcademicPlan.Offering;
import jp.m.multi.dto.settings.AcademicPlan.Term;

public final class AcademicPlanService {
    private final DataSource source;
    private final Clock clock;
    private final AcademicPlanDao dao=new AcademicPlanDao();

    public AcademicPlanService(DataSource source,Clock clock) {
        this.source=source;
        this.clock=clock;
    }

    private static void requireStaff(LoginUserDto actor) {
        if(actor==null || actor.getAccountType()!=AccountType.STAFF) throw new SecurityException();
    }

    public AcademicPlan read(LoginUserDto actor,int year,long curriculum) throws SQLException {
        requireStaff(actor);
        LocalDate today=LocalDate.now(clock);
        try(var c=source.getConnection()) {
            var years=dao.years(c);
            if(year==0) year=today.minusMonths(3).getYear();
            if(!years.isEmpty() && !years.contains(year)) year=years.getFirst();
            var courses=dao.courses(c,year);
            var selected=curriculum==0?null:courses.stream().filter(t->t.id()==curriculum).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("選択年度の課程を指定してください。"));
            return new AcademicPlan(year,today,years,dao.terms(c,year,false),courses,dao.choices(c),
                    dao.classes(c,year),selected,selected==null?List.of():dao.offerings(c,curriculum),dao.periods(c,today));
        }
    }

    private void change(LoginUserDto actor,Jdbc.Work operation) throws SQLException {
        requireStaff(actor);
        try {
            Jdbc.transaction(source,operation);
        } catch(SQLException ex) {
            switch(ex.getErrorCode()) {
                case 1062 -> throw new IllegalArgumentException("年度・コース・学年または開講科目が重複しています。");
                case 1217,1451 -> throw new IllegalArgumentException("履修・時間割・座席表などが参照しています。使用中の課程や科目は変更できません。");
                case 1216,1452,3819 -> throw new IllegalArgumentException("年度・課程・科目の組み合わせと入力範囲を確認してください。");
                case 1205,1213 -> throw new ConcurrentModificationException("他の登録と競合しました。再表示してください。");
                case 1644 -> throw new IllegalArgumentException("登録済みの履修・授業・時間割と矛盾します。対象の学期・開講区分・時限を確認してください。");
                default -> throw ex;
            }
        }
    }

    private List<Term> terms(Connection c,int year) throws SQLException {
        var terms=dao.terms(c,year,true);
        if(terms.size()!=2) throw new IllegalArgumentException("学校年度と前後期を登録してください。");
        return terms;
    }

    public void term(LoginUserDto actor,int year,long id,long version,LocalDate start,LocalDate end) throws SQLException {
        change(actor,c->{
            var terms=terms(c,year);
            var term=terms.stream().filter(t->t.id()==id && t.version()==version).findFirst()
                    .orElseThrow(()->new ConcurrentModificationException("学期が変更されています。再表示してください。"));
            validateDates(year,term,start,end,LocalDate.now(clock));
            if (term.number()==1 ? !end.isBefore(terms.getLast().start()) : !start.isAfter(terms.getFirst().end()))
                throw new IllegalArgumentException("前期の終了日は後期の開始日より前にしてください。");
            dao.changeTerm(c,term,start,end);
        });
    }

    static void validateDates(int year,Term term,LocalDate start,LocalDate end,LocalDate today) {
        if(!term.start().isAfter(today) || !start.isAfter(today) || start.isAfter(end)
                || start.isBefore(LocalDate.of(year,4,1)) || end.isAfter(LocalDate.of(year+1,3,31)))
            throw new IllegalArgumentException("開始前の学期を選び、同じ年度内の将来の日付を開始日・終了日の順に指定してください。");
        if(term.start().equals(start) && term.end().equals(end))
            throw new IllegalArgumentException("日付が変更されていません。");
    }

    public void rebuild(LoginUserDto actor,int year,long curriculum,long version,long course,int grade,long classroom)
            throws SQLException {
        change(actor,c->{
            if(!terms(c,year).getFirst().start().isAfter(LocalDate.now(clock)) || grade<1 || grade>65535)
                throw new IllegalArgumentException("前期開始前の未使用課程と正しい学年を指定してください。");
            dao.rebuild(c,year,curriculum,version,course,grade,classroom);
        });
    }

    public void offering(LoginUserDto actor,int year,long curriculum,long version,long subject,String first,String second,
                         boolean confirmed) throws SQLException {
        change(actor,c->{
            var terms=terms(c,year);
            var current=dao.offerings(c,curriculum).stream().filter(o->o.subject()==subject && o.version()==version)
                    .findFirst().orElseThrow(()->new ConcurrentModificationException("開講計画が変更されています。再表示してください。"));
            validateOffering(terms,current,first,second,confirmed,LocalDate.now(clock));
            dao.changeOffering(c,year,curriculum,current,first,second);
        });
    }

    static void validateOffering(List<Term> terms,Offering current,String first,String second,
                                 boolean confirmed,LocalDate today) {
        String[] before={current.first(),current.second()},after={first,second};
        if(before[0].equals(first) && before[1].equals(second))
            throw new IllegalArgumentException("開講計画が変更されていません。");
        for(int i=0;i<2;i++) {
            if(before[i].equals(after[i])) continue;
            if(after[i]==null || !Set.of("OFF","REQUIRED","ELECTIVE").contains(after[i])
                    || current.hr() && after[i].equals("ELECTIVE"))
                throw new IllegalArgumentException("学期ごとに開講区分を選択してください。朝HRは必修です。");
            if(!terms.get(i).start().isAfter(today))
                throw new IllegalArgumentException("開始済みの学期の開講区分は変更できません。");
        }
        if(first.equals("OFF") && second.equals("OFF") && !confirmed)
            throw new IllegalArgumentException("両学期とも非開講とする場合は、年度科目を外す確認欄を選択してください。");
    }

    public void period(LoginUserDto actor,long period,long version,LocalDate start,String name,String from,String until)
            throws SQLException {
        change(actor,c->{
            if(name==null || name.isBlank() || name.codePointCount(0,name.length())>80
                    || start==null || !start.isAfter(LocalDate.now(clock)) || start.getYear()>9999
                    || SettingsService.time(from).compareTo(SettingsService.time(until))>=0)
                throw new IllegalArgumentException("将来の時限名と開始・終了時刻を確認してください。");
            dao.changePeriod(c,period,start,name,from,until,version);
        });
    }
}
