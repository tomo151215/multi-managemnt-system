<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div id="student-year" class="space-y-5">
<c:if test="${fullRecord}"><%@ include file="reports.jspf" %></c:if>
<c:if test="${fullRecord or filters.tab=='profile'}">
<article class="card border border-base-300 bg-base-100">
  <div class="card-body gap-4">
    <div class="flex items-center justify-between gap-3"><h2 class="card-title">${record.year}年度の所属</h2>
      <span class="badge" data-tone="${record.status == '在籍' ? 'positive' : record.status == '休学' ? 'warning' : 'muted'}"><c:out value="${record.status}" /></span>
    </div>
    <c:set var="m" value="${record.affiliation}" />
    <c:choose>
      <c:when test="${not empty m}">
        <dl class="grid grid-cols-2 gap-4 rounded-xl bg-base-200/60 p-4 lg:grid-cols-4">
          <div><dt class="text-xs text-base-content/70">学科</dt><dd class="mt-1 font-medium"><c:out value="${m.department}" /></dd></div>
          <div><dt class="text-xs text-base-content/70">コース</dt><dd class="mt-1 font-medium"><c:out value="${m.course}" /></dd></div>
          <div><dt class="text-xs text-base-content/70">学年・クラス</dt><dd class="mt-1 font-medium"><c:out value="${m.getClassLabel()}" /></dd></div>
          <div><dt class="text-xs text-base-content/70">担任</dt><dd class="mt-1 font-medium"><c:out value="${m.teacher}" default="設定未完了" /></dd></div>
        </dl>
      </c:when>
      <c:otherwise><p class="text-sm">この年度の所属は登録されていません。</p></c:otherwise>
    </c:choose>
    <c:forEach var="termRow" items="${record.memberships}">
      <c:if test="${empty termRow.teacher or not termRow.enrollmentReady or not termRow.timetableReady}">
        <p class="alert alert-warning text-sm">${termRow.getTermName()}は設定未完了です。
          <c:if test="${empty termRow.teacher}">担任が未登録です。</c:if>
          <c:if test="${not termRow.enrollmentReady}">履修の設定が揃っていません。</c:if>
          <c:if test="${not termRow.timetableReady}">時間割の設定が揃っていません。</c:if>
        </p>
      </c:if>
    </c:forEach>
    <c:if test="${not empty record.memberships}">
      <details class="collapse collapse-arrow border border-base-300">
        <summary class="collapse-title font-semibold">${record.year}年度の学期別所属</summary>
        <ul class="collapse-content space-y-2 text-sm">
          <c:forEach var="termRow" items="${record.memberships}">
            <li><strong>${termRow.getTermName()}</strong>　<c:out value="${termRow.start}" /> ～ <c:out value="${termRow.end}" />
              ／ <c:out value="${termRow.department}" /> <c:out value="${termRow.course}" /> <c:out value="${termRow.getClassLabel()}" />
              ／ 担任 <c:out value="${termRow.teacher}" default="未登録" /> ／ ${termRow.status == 'LEAVE' ? '休学' : '在籍'}
            </li>
          </c:forEach>
        </ul>
      </details>
    </c:if>
  </div>
</article>
</c:if>

<c:if test="${fullRecord}"><div class="study-totals">
  <div class="stat">
    <div class="stat-title">認定出席ペース</div>
    <div class="stat-value" data-tone="${a.total == 0 ? 'muted' : 3 * a.credited >= 2 * a.total ? 'positive' : 'negative'}"><c:choose><c:when test="${a.total > 0}"><fmt:formatNumber value="${a.getPace()}" maxFractionDigits="2" /><span class="text-lg">%</span></c:when><c:otherwise><span class="text-xl">実績なし</span></c:otherwise></c:choose></div>
    <div class="stat-desc">認定 ${a.credited} ／ 実施済み ${a.total} コマ</div>
  </div>
  <div class="stat">
    <div class="stat-title">公開成績の平均点</div>
    <div class="stat-value" data-tone="${record.gradeSummary.mean == null ? 'muted' : 'info'}"><c:choose><c:when test="${record.gradeSummary.mean != null}"><fmt:formatNumber value="${record.gradeSummary.mean}" minFractionDigits="2" maxFractionDigits="2" /><span class="text-lg">点</span></c:when><c:otherwise><span class="text-xl">公開成績なし</span></c:otherwise></c:choose></div>
    <div class="stat-desc">学期評価 ${record.gradeSummary.publishedMarks} 件 ／ 履修 ${record.gradeSummary.subjects} 科目</div>
  </div>
  <div class="stat">
    <div class="stat-title">資格の合格件数</div>
    <div class="stat-value" data-tone="${record.passes > 0 ? 'violet' : 'muted'}">${record.passes}<span class="text-lg">件</span></div>
    <div class="stat-desc">${record.year}年度に受験した資格</div>
  </div>
</div>

</c:if>
<c:choose>
  <c:when test="${filters.tab=='profile'}"><input type="hidden" name="tab" value="profile" form="student-year-form"></c:when>
  <c:otherwise><jsp:include page="tabs.jsp" /></c:otherwise>
</c:choose>
</div>
