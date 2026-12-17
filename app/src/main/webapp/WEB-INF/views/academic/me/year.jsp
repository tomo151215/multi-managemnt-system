<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div id="student-year" class="workspace-stack">
<c:if test="${fullRecord}">
<article class="workspace-panel space-y-3">
    <div class="workspace-head"><h2 class="text-lg font-bold"><span class="tabular-nums">${record.year}年度</span> <span>所属</span></h2>
      <span class="badge tone-chip" data-kind="${record.status == '在籍' ? 'PRESENT' : record.status == '休学' ? 'LATE' : 'UNSET'}"><c:out value="${record.status}" /></span>
    </div>
    <c:set var="m" value="${record.affiliation}" />
    <c:choose>
      <c:when test="${not empty m}">
        <dl class="grid grid-cols-2 gap-3 border-y border-base-300 py-3 text-sm wrap-anywhere md:grid-cols-4">
          <div><dt class="text-xs text-base-content/70">学科</dt><dd class="mt-1 font-medium" data-no-translate><c:out value="${m.department}" /></dd></div>
          <div><dt class="text-xs text-base-content/70">コース</dt><dd class="mt-1 font-medium" data-no-translate><c:out value="${m.course}" /></dd></div>
          <div><dt class="text-xs text-base-content/70">学年・クラス</dt><dd class="mt-1 font-medium" data-no-translate><c:out value="${m.getClassLabel()}" /></dd></div>
          <div><dt class="text-xs text-base-content/70">担任</dt><dd class="mt-1 font-medium" ${empty m.teacher ? '' : 'data-no-translate'}><c:out value="${m.teacher}" default="設定未完了" /></dd></div>
        </dl>
      </c:when>
      <c:otherwise><p class="text-sm">この年度の所属は登録されていません。</p></c:otherwise>
    </c:choose>
    <c:forEach var="termRow" items="${record.memberships}">
      <c:if test="${empty termRow.teacher or not termRow.enrollmentReady or not termRow.timetableReady}">
        <div class="alert alert-warning alert-soft text-sm">
          <strong><span>${termRow.getTermName()}</span>　<span>設定未完了</span></strong>
          <p class="flex flex-wrap gap-1">
            <c:if test="${empty termRow.teacher}"><span>担任が未登録です。</span></c:if>
            <c:if test="${not termRow.enrollmentReady}"><span>履修の設定が揃っていません。</span></c:if>
            <c:if test="${not termRow.timetableReady}"><span>時間割の設定が揃っていません。</span></c:if>
          </p>
        </div>
      </c:if>
    </c:forEach>
    <div class="record-actions">
    <c:if test="${not empty record.memberships}">
      <ui:taskPanel id="record-memberships" title="学期別の所属">
        <p class="mb-3 font-semibold wrap-anywhere"><bdi data-no-translate><c:out value="${p.number}"/>　<c:out value="${p.name}"/></bdi> <span>${record.year}年度</span></p>
        <ul class="space-y-3 text-sm wrap-anywhere">
          <c:forEach var="termRow" items="${record.memberships}">
            <li><strong>${termRow.getTermName()}</strong>　<c:out value="${termRow.start}" /> ～ <c:out value="${termRow.end}" />
              <p data-no-translate><c:out value="${termRow.department}" /> <c:out value="${termRow.course}" /> <c:out value="${termRow.getClassLabel()}" /></p>
              <span>担任</span> <bdi ${empty termRow.teacher ? '' : 'data-no-translate'}><c:out value="${termRow.teacher}" default="未登録" /></bdi> ／ <span>${termRow.status == 'LEAVE' ? '休学' : '在籍'}</span>
            </li>
          </c:forEach>
        </ul>
      </ui:taskPanel>
    </c:if>
    <%@ include file="reports.jspf" %>
    </div>
</article>
</c:if>

<c:if test="${fullRecord}"><div class="stats study-totals">
  <div class="stat">
    <div class="stat-title">認定出席ペース</div>
    <div class="stat-value ink" data-kind="${a.total == 0 ? 'UNSET' : 3 * a.credited >= 2 * a.total ? 'PRESENT' : 'ABSENT'}"><c:choose><c:when test="${a.total > 0}"><fmt:formatNumber value="${a.getPace()}" maxFractionDigits="2" /><span class="text-lg">%</span></c:when><c:otherwise><span class="text-xl">実績なし</span></c:otherwise></c:choose></div>
    <div class="stat-desc"><span>認定</span> ${a.credited} ／ <span>実施済み</span> ${a.total} <span>コマ</span></div>
  </div>
  <div class="stat">
    <div class="stat-title">公開成績の平均点</div>
    <div class="stat-value ink" data-kind="${record.gradeSummary.mean == null ? 'UNSET' : 'LESSON'}"><c:choose><c:when test="${record.gradeSummary.mean != null}"><fmt:formatNumber value="${record.gradeSummary.mean}" minFractionDigits="2" maxFractionDigits="2" /><span class="text-lg">点</span></c:when><c:otherwise><span class="text-xl">公開成績なし</span></c:otherwise></c:choose></div>
    <div class="stat-desc"><span>学期評価</span> ${record.gradeSummary.publishedMarks} <span>件</span> ／ <span>履修</span> ${record.gradeSummary.subjects} <span>科目</span></div>
  </div>
  <div class="stat">
    <div class="stat-title">資格の合格件数</div>
    <div class="stat-value ink" data-kind="${record.passes > 0 ? 'EVENT' : 'UNSET'}">${record.passes}<span class="text-lg">件</span></div>
    <div class="stat-desc"><span>${record.year}年度</span> <span>受験分</span></div>
  </div>
</div>

</c:if>
<jsp:include page="tabs.jsp" />
</div>
