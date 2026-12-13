package jp.m.multi.service.settings;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.settings.SeatingDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.SeatingPage;
import jp.m.multi.dto.settings.SeatingPage.*;

public final class SeatingService {
    private final DataSource source;
    private final Clock clock;
    private final SeatingDao dao = new SeatingDao();

    public SeatingService(DataSource source, Clock clock) {
        this.source=source;
        this.clock=clock;
    }

    private static void staff(LoginUserDto actor) {
        if (actor==null || actor.getAccountType()!=AccountType.STAFF) throw new SecurityException();
    }

    public SeatingPage load(LoginUserDto actor, Integer year, Long planId, LocalDate requested) throws SQLException {
        staff(actor);
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        try (var c=source.getConnection()) {
            var years=dao.years(c);
            int current=tomorrow.minusDays(1).minusMonths(3).getYear();
            int selected=year==null ? (years.contains(current) || years.isEmpty() ? current : years.getFirst()) : year;
            if (!years.isEmpty() && !years.contains(selected)) throw new IllegalArgumentException("年度を選択してください。");
            var plans=dao.plans(c,selected,null);
            Plan plan=planId==null ? null : plans.stream().filter(p->p.id()==planId).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("年度に対応する座席表を選択してください。"));
            List<Layout> layouts=plan==null ? List.of() : dao.layouts(c,plan.id(),false);
            LocalDate day=requested;
            if (day==null) {
                day=tomorrow;
                if (plan!=null && day.isAfter(plan.end())) day=plan.end();
                if (plan!=null && day.isBefore(plan.start())) day=plan.start();
                if (!layouts.isEmpty() && day.isBefore(layouts.getLast().start())) day=layouts.getLast().start();
            }
            Layout layout=active(layouts,day);
            LocalDate end=layout==null ? null : until(c,layouts,selected,day);
            return new SeatingPage(selected,years,dao.rooms(c),dao.scopes(c,selected),plans,plan,layouts,layout,day,
                    tomorrow,end,end==null ? List.of() : dao.students(c,plan.id(),day,day),
                    layout==null ? List.of() : dao.seats(c,layout.id(),day),
                    layout==null ? List.of() : dao.history(c,layout.id(),false));
        }
    }

    static Layout active(List<Layout> layouts, LocalDate day) {
        return layouts.stream().filter(l->!l.start().isAfter(day)).max(Comparator.comparing(Layout::start)).orElse(null);
    }

    private LocalDate until(Connection c,List<Layout> layouts,int year,LocalDate day) throws SQLException {
        LocalDate end=dao.termEnd(c,year,day);
        return end==null ? null : beforeNext(layouts,day,end);
    }

    static LocalDate beforeNext(List<Layout> layouts, LocalDate start, LocalDate end) {
        for (Layout layout:layouts) {
            if (layout.start().isAfter(start) && !layout.start().isAfter(end)) end=layout.start().minusDays(1);
        }
        return end;
    }

    static Set<String> disabled(int rows,int cols,String input) {
        if (rows<1 || cols<1 || (long)rows*cols>400) {
            throw new IllegalArgumentException("行・列には正の整数を指定してください。利用しない位置を含めて400マスまでです。");
        }
        Set<String> result=new HashSet<>();
        if (input==null || input.isBlank()) return result;
        for (String seat:input.strip().split("[\\s、,　]+")) {
            if (!seat.matches("[1-9][0-9]{0,4}-[1-9][0-9]{0,4}")) {
                throw new IllegalArgumentException("利用しない位置は「行-列」を空白で区切って入力してください。");
            }
            String[] parts=seat.split("-");
            if (Integer.parseInt(parts[0])>rows || Integer.parseInt(parts[1])>cols || !result.add(seat)) {
                throw new IllegalArgumentException("利用しない位置の範囲と重複を確認してください。");
            }
        }
        return result;
    }

    private Plan lock(Connection c,int year,long id,long version) throws SQLException {
        return dao.plans(c,year,id).stream().filter(p->p.version()==version).findFirst()
                .orElseThrow(()->new IllegalArgumentException("座席表が更新されています。再表示してください。"));
    }

    public long addLayout(LoginUserDto actor,int year,long id,long version,String scopeKey,long room,String name,
            LocalDate start,int rows,int cols,String unavailable) throws SQLException {
        staff(actor);
        var disabled=disabled(rows,cols,unavailable);
        if (year<1000 || year>9998) throw new IllegalArgumentException("年度を確認してください。");
        long[] result={id};
        Jdbc.transaction(source,c->{
            if (id==0) {
                if (name==null || name.isBlank() || name.codePointCount(0,name.length())>150) {
                    throw new IllegalArgumentException("座席表名を150文字以内で入力してください。");
                }
                var scope=dao.scopes(c,year).stream().filter(s->s.key().equals(scopeKey)).findFirst()
                        .orElseThrow(()->new IllegalArgumentException("年度と座席表の対象を確認してください。"));
                result[0]=dao.createPlan(c,scope,room,name.strip());
            }
            Plan plan=lock(c,year,result[0],version);
            if (!start.isAfter(LocalDate.now(clock)) || start.isBefore(plan.start()) || start.isAfter(plan.end())) {
                throw new IllegalArgumentException("適用開始日は対象期間内の明日以降を指定してください。");
            }
            var layouts=dao.layouts(c,plan.id(),true);
            if (layouts.stream().anyMatch(v->v.start().equals(start))) throw new IllegalArgumentException("同じ適用開始日の版があります。");
            dao.addLayout(c,plan.id(),plan.room(),start,beforeNext(layouts,start,plan.end()),rows,cols,disabled);
            dao.bump(c,plan);
        });
        return result[0];
    }

    public void change(LoginUserDto actor,int year,long id,long version,long layoutId,LocalDate start,
            LocalDate end, Map<String,Long> desired) throws SQLException {
        staff(actor);
        if (!start.isAfter(LocalDate.now(clock)) || end.isBefore(start)) {
            throw new IllegalArgumentException("席替えの開始日と終了日は明日以降の正しい期間を指定してください。");
        }
        Jdbc.transaction(source,c->{
            Plan plan=lock(c,year,id,version);
            var layouts=dao.layouts(c,id,true);
            var layout=active(layouts,start);
            LocalDate max=until(c,layouts,year,start);
            if (layout==null || layout.id()!=layoutId || max==null || end.isAfter(max) || end.isAfter(plan.end())) {
                throw new IllegalArgumentException("選択中の座席表版・学期の期間を確認してください。");
            }
            var history=dao.history(c,layoutId,true);
            var seats=dao.seats(c,layoutId,start);
            var changed=changes(seats,desired,dao.students(c,id,start,end));
            var affected=history.stream().filter(h->changed.containsKey(h.row()+"-"+h.col())
                    && !h.start().isAfter(end) && (h.end()==null || !h.end().isBefore(start))).toList();
            for (History old:affected) {
                if (old.start().isAfter(start) || (old.end()!=null && old.end().isBefore(end))) {
                    throw new IllegalArgumentException("指定期間内に別の割当境界があります。期間を分けて変更してください。");
                }
                dao.truncate(c,old,start);
            }
            // 交換する両席を先に空け、変更期間の後は元の割当に戻す。
            for (History old:affected) {
                if (old.end()==null || old.end().isAfter(end)) {
                    dao.assign(c,layoutId,old.row(),old.col(),old.student(),end.plusDays(1),old.end());
                }
            }
            for (Seat seat:changed.values()) {
                if (seat.student()!=null) dao.assign(c,layoutId,seat.row(),seat.col(),seat.student(),start,end);
            }
            dao.refreshLessons(c,layoutId,start,end);
            dao.bump(c,plan);
        });
    }

    static Map<String,Seat> changes(List<Seat> seats,Map<String,Long> desired,List<Option> roster) {
        var eligible=new HashSet<Long>();
        roster.forEach(s->eligible.add(s.id()));
        var assigned=new HashSet<Long>();
        var changed=new LinkedHashMap<String,Seat>();
        int count=0;
        for (Seat seat:seats) {
            if (!seat.usable()) continue;
            String key=seat.row()+"-"+seat.col();
            if (!desired.containsKey(key)) throw new IllegalArgumentException("利用可能な席の指定が不足しています。");
            count++;
            Long student=desired.get(key);
            if (student!=null && !assigned.add(student)) throw new IllegalArgumentException("同じ生徒を複数の席に割り当てることはできません。");
            if (!Objects.equals(student,seat.student())) {
                if (student!=null && !eligible.contains(student)) throw new IllegalArgumentException("割当期間に在籍・履修中の生徒を選んでください。");
                changed.put(key,new Seat(seat.row(),seat.col(),true,student,null));
            }
        }
        if (count!=desired.size()) throw new IllegalArgumentException("利用しない位置には割り当てられません。");
        if (changed.isEmpty()) throw new IllegalArgumentException("変更する席を選択してください。");
        return changed;
    }
}
