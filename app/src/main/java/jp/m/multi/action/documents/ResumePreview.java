package jp.m.multi.action.documents;

import jakarta.servlet.http.HttpServletRequest;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import jp.m.multi.dto.documents.DocumentPage;
import jp.m.multi.util.Web;

/** 紙面の生成が成功した版だけを確認対象にする。セッションに画像・本文・PDFは置かない。 */
record ResumePreview(long student, long resume, long version, LocalDate date) implements Serializable {
    private static final String KEY = ResumePreview.class.getName();

    static ResumePreview of(DocumentPage page) {
        return new ResumePreview(page.studentId(),page.resume().id(),page.resume().version(),page.today());
    }

    void remember(HttpServletRequest request) {
        var session = request.getSession();
        synchronized (session) {
            var recent = new LinkedHashSet<ResumePreview>();
            if (session.getAttribute(KEY) instanceof ResumePreview[] items) {
                for (var item : items) {
                    if (date.equals(item.date) && item.resume!=resume) recent.add(item);
                }
            }
            // 複数タブでの確認を許容しつつ、教職員の連続操作でもセッションを肥大化させない。
            if (recent.size()>=32) recent.removeFirst();
            recent.add(this);
            session.setAttribute(KEY,recent.toArray(ResumePreview[]::new));
        }
    }

    boolean confirmed(HttpServletRequest request) {
        return "1".equals(Web.singleParameter(request,"confirmed"))
                && Long.toString(version).equals(Web.singleParameter(request,"version"))
                && date.toString().equals(Web.singleParameter(request,"date"))
                && request.getSession().getAttribute(KEY) instanceof ResumePreview[] items
                && java.util.Arrays.asList(items).contains(this);
    }
}
