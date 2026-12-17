<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="a" value="${record.attendance}"/>
<c:set var="statusLabels" value="${{'PRESENT':'出席','EXCUSED':'公欠','LATE':'遅刻','EARLY':'早退','ABSENT':'欠席','UNCONFIRMED':'未確定'}}"/>
<c:set var="gradesTab" value="${filters.tab=='grades'}"/>
<div class="learning" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="workspace-head">
    <h1 data-page-heading tabindex="-1"><c:out value="${pageTitle}"/></h1>
    <form method="get" class="${gradesTab?'grade-filters':''}" action="<c:url value='/app/academic/me'/>" hx-get="<c:url value='/app/academic/me'/>" hx-trigger="change, submit">
      <input type="hidden" name="tab" value="${filters.tab}">
      <c:if test="${gradesTab}">
        <label for="record-year">表示年度</label>
        <label for="grade-period">評価期間</label>
        <label for="grade-publication">公開状況</label>
      </c:if>
      <select id="record-year" name="year" class="select w-auto" aria-label="表示年度">
        <c:if test="${gradesTab}"><option value="">全年度</option></c:if>
        <c:forEach var="year" items="${record.years}">
          <option value="${year}" ${year==record.year and (not gradesTab or not empty filters.year)?'selected':''}>${year}年度</option>
        </c:forEach>
      </select>
      <c:if test="${gradesTab}">
        <select id="grade-period" class="select w-auto" name="term">
          <c:forEach var="period" items="${['全期間','前期','後期','年間']}" varStatus="i">
            <option value="${i.index}" ${i.index==filters.term?'selected':''}>${period}</option>
          </c:forEach>
        </select>
        <select id="grade-publication" class="select w-auto" name="publication">
          <option value="all">すべて</option>
          <option value="public" ${filters.publication=='public'?'selected':''}>公開済み</option>
          <option value="unpublished" ${filters.publication=='unpublished'?'selected':''}>未公開</option>
        </select>
      </c:if>
      <noscript><button class="btn">表示</button></noscript>
    </form>
  </header>
  <c:choose>
    <c:when test="${gradesTab}"><%@ include file="me/grade-summary.jspf" %></c:when>
    <c:when test="${filters.tab=='qualifications'}"><%@ include file="me/qualification-timeline.jspf" %></c:when>
    <c:otherwise>
      <%@ include file="me/activity.jspf" %>
      <%@ include file="me/subject-progress.jspf" %>
    </c:otherwise>
  </c:choose>
</div>
