package jp.m.multi.service.career;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import jp.m.multi.dao.career.CareerDao;
import jp.m.multi.dao.career.CareerEditDao;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dto.career.CareerForm;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.career.Career.*;

public final class CareerService {
    private static final Set<String> KINDS=Set.of("CONSIDER","BRIEFING","DOCUMENT","WEB_TEST",
            "WRITTEN","INTERVIEW_1","INTERVIEW_2","INTERVIEW_3","INTERVIEW_4","FINAL","OTHER");
    private static final Set<String> STATES=Set.of("CONSIDERING","APPLIED","SELECTING","INFORMAL_OFFER",
            "OFFER","REJECTED","WITHDRAWN","CANCELLED");
    private final DataSource source;
    private final CareerDao dao = new CareerDao();
    private final CareerEditDao edits = new CareerEditDao();

    public CareerService(DataSource source) { this.source = source; }

    public long save(LoginUserDto actor, CareerForm form) throws SQLException {
        long owner = owner(actor);
        String operation = form.value("operation","");
        boolean master = operation.equals("company") || operation.equals("office");
        if (master != (owner==0)) throw new SecurityException();
        if (operation.equals("step") && (!KINDS.contains(form.value("kind","")) || !Set.of("HOME","COMPANY","SCHOOL","OTHER","TBD")
                .contains(form.value("venue",""))))
            throw new IllegalArgumentException("選考種別と会場を選んでください。");
        return Jdbc.transactionResult(source,c -> {
            if (!master) return edits.student(c,owner,actor.getAccountId(),form,operation);
            edits.master(c,form,operation);
            return 0L;
        });
    }

    static long owner(LoginUserDto user) {
        if (user == null || user.getProfileId() <= 0 || user.getAccountType() == null) throw new SecurityException();
        return user.getAccountType()==AccountType.STUDENT ? user.getProfileId() : 0;
    }

    public Overview dashboard(LoginUserDto user) throws SQLException {
        long student = owner(user);
        if (student == 0) throw new SecurityException();
        return Jdbc.transactionResult(source, c -> {
            var active = dao.activeApplications(c, student);
            var stats = statistics(dao.cohort(c), student, "course");
            return new Overview(active, null, List.of(), stats, dao.stages(c, active));
        });
    }

    public Overview load(LoginUserDto user, Filter filter) throws SQLException {
        long owner = owner(user);
        if (filter.student()<0 || filter.application()<0 || filter.page()<1 || filter.search().length()>254
                || (!filter.kind().isEmpty() && !KINDS.contains(filter.kind()))
                || (!filter.state().isEmpty() && !STATES.contains(filter.state()))
                || !Set.of("","UNKNOWN","PASSED","FAILED","NA").contains(filter.result())
                || !Set.of("course","class","department","level").contains(filter.cohort())
                || !Set.of("number","applications","offers").contains(filter.sort()))
            throw new IllegalArgumentException("表示条件を確認してください。");
        if (owner!=0 && (filter.student()!=0 || filter.mine())) throw new SecurityException();
        return Jdbc.transactionResult(source, c -> {
            if (filter.application()!=0) {
                return new Overview(List.of(),dao.detail(c,owner,filter.application()),List.of(),null,java.util.Map.of());
            }
            var all = dao.cohort(c);
            var students = owner==0 ? all.stream().sorted(switch (filter.sort()) {
                case "offers" -> Comparator.comparingInt(Counts::currentOffers);
                case "applications" -> Comparator.comparingInt(Counts::applications);
                default -> Comparator.comparing(Counts::student);
            }).toList() : List.<Counts>of();
            var visible = students.stream().filter(s -> filter.includes(s,user.getProfileId())).toList();
            // 範囲の切替で選択済みの生徒が外れたら、その範囲の全員に戻す。
            long target = owner!=0 ? owner : filter.student();
            if (filter.mine() && visible.stream().noneMatch(s -> s.studentId()==filter.student())) target=0;
            var stats = statistics(all,target,filter.cohort());
            var apps=dao.applications(c,target,filter,visible);
            return new Overview(apps,null,
                    students,stats,dao.stages(c,apps));
        });
    }

    public Companies companies(LoginUserDto user, long company, String search) throws SQLException {
        owner(user);
        try (var c = source.getConnection()) {
            return dao.companies(c,company,search);
        }
    }

    private static long group(Counts row,String cohort) {
        return switch (cohort) {
            case "department" -> row.department();
            case "class" -> row.classId();
            case "level" -> row.level();
            case "course" -> row.course();
            default -> throw new IllegalArgumentException("比較対象を選択してください。");
        };
    }

    /** 先に在籍者全員で比較基準を算出し、その後で表示対象を絞る。 */
    public List<Support> support(List<Counts> all,String cohort,int maxApplications,int maxOffers,boolean attention) {
        if (maxApplications<0 || maxOffers<0) throw new IllegalArgumentException("件数は0以上で指定してください。");
        var groups=all.stream().collect(Collectors.groupingBy(row->group(row,cohort)));
        var baselines=new java.util.HashMap<Long,Statistics>();
        groups.forEach((key,rows)->baselines.put(key,compare(rows.getFirst(),rows)));
        return all.stream().filter(row->row.applications()<=maxApplications && row.currentOffers()<=maxOffers)
                .map(row->{
                    Statistics basis=baselines.get(group(row,cohort));
                    return new Support(row,low(row.applications(),basis.size(),basis.applications()),
                            low(row.currentOffers(),basis.size(),basis.currentOffers()),
                            low(row.totalOffers(),basis.size(),basis.totalOffers()));
                }).filter(row->!attention || row.applicationsLow() || row.offersLow() || row.totalLow()).toList();
    }

    static Statistics statistics(List<Counts> all, long studentId, String cohort) {
        var me = all.stream().filter(s -> s.studentId()==studentId).findFirst().orElse(null);
        if (me == null) return null;
        return compare(me,all.stream().filter(s->group(s,cohort)==group(me,cohort)).toList());
    }

    private static Statistics compare(Counts me,List<Counts> peers) {
        return new Statistics(me.student(),peers.size(),metric(me,peers,Counts::applications),
                metric(me,peers,Counts::currentOffers),metric(me,peers,Counts::totalOffers));
    }

    private static boolean low(int value,int size,Metric basis) {
        return size>2 && value<basis.average() && value<basis.median();
    }

    private static Metric metric(Counts me,List<Counts> peers,ToIntFunction<Counts> field) {
        int[] values = peers.stream().mapToInt(field).sorted().toArray();
        int size = values.length;
        double median = (values[(size-1)/2] + (double) values[size/2])/2;
        double average = Arrays.stream(values).average().orElseThrow();
        int value = field.applyAsInt(me);
        return new Metric(value,average,median,size>2 && value<average && value<median);
    }
}
