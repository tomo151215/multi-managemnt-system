package jp.m.multi.action.settings;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.dto.settings.Setup.Term;
import jp.m.multi.util.Web;

/** 生徒要録への導線は持たず、学校設定内の年度・検索結果だけを引き継ぐ。 */
record EnrollmentContext(Term term, StudentDirectoryFilter search, long student, long course, String status) {
    static final String NOTICE = "settings.enrollment.saved";
    private static final Set<String> VIEW = Set.of("year","term","q","page","student","course","status");
    private static final Set<String> SAVE = Set.of("year","term","q","page","student","course","status",
            "revision","csrfToken","confirmed","elective");

    static String value(HttpServletRequest req,String key,String fallback) {
        if (req.getParameterValues(key)==null) return fallback;
        String value=Web.singleParameter(req,key);
        if (value==null) throw new IllegalArgumentException("設定の表示条件が重複しています。");
        return value;
    }

    static Term select(List<Term> terms,int year,long id) {
        return terms.stream().filter(t->t.year()==year && (id==0 || t.id()==id)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("年度と学期を確認してください。"));
    }

    static EnrollmentContext parse(HttpServletRequest req,List<Term> terms,boolean save) {
        if (!(save?SAVE:VIEW).containsAll(req.getParameterMap().keySet()))
            throw new IllegalArgumentException("指定できない表示条件です。");
        if (terms.isEmpty()) throw new IllegalArgumentException("年度と学期を確認してください。");
        int year=Integer.parseInt(value(req,"year",save?"":String.valueOf(terms.getFirst().year())));
        long term=Long.parseLong(value(req,"term",save?"":"0"));
        long student=Long.parseLong(value(req,"student",save?"":"0"));
        long course=Long.parseLong(value(req,"course",save?"":"0"));
        String status=value(req,"status","");
        if (student<0 || course<0 || (student==0 && (course!=0 || !status.isEmpty()))
                || (save && (student==0 || term<=0 || course==0 || !"yes".equals(value(req,"confirmed","")))))
            throw new IllegalArgumentException("所属と履修内容を確認してください。");
        var selected=select(terms,year,term);
        var search=new StudentDirectoryFilter(year,selected.number(),"all",value(req,"q",""),"number",
                Integer.parseInt(value(req,"page","1")));
        return new EnrollmentContext(selected,search,student,course,status);
    }

    String studentUrl() {
        return "/app/settings/enrollment?year="+term.year()+"&term="+term.id()+"&student="+student+
                "&page="+search.page()+"&q="+URLEncoder.encode(search.query(),StandardCharsets.UTF_8);
    }
}
