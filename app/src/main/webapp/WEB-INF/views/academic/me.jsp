<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<fmt:setLocale value="ja_JP" />
<c:set scope="request" var="staffView" value="${not empty staffStudentId}" />
<c:set scope="request" var="fullRecord" value="${staffView and not focusedRecord}"/>
<c:set scope="request" var="recordPath" value="/app/academic/students" />
<c:url scope="request" var="meUrl" value="${recordPath}" />
<c:set scope="request" var="p" value="${record.profile}" />
<c:set scope="request" var="a" value="${record.attendance}" />
<c:set scope="request" var="statusLabels" value="${{'PRESENT':'出席','EXCUSED':'公欠','LATE':'遅刻','EARLY':'早退','ABSENT':'欠席','UNCONFIRMED':'未確定'}}" />
<c:set scope="request" var="periods" value="${['全期間','前期','後期','年間']}" />
<c:choose>
  <c:when test="${partial == 'student-results'}"><jsp:include page="me/results.jsp" /></c:when>
  <c:when test="${partial == 'student-tabs'}"><jsp:include page="me/tabs.jsp" /></c:when>
  <c:when test="${partial == 'student-year'}"><jsp:include page="me/year.jsp" /></c:when>
  <c:otherwise>
    <div class="student-info-page workspace-stack" hx-boost="true"
         hx-swap="outerHTML show:none focus-scroll:false" hx-push-url="true" hx-sync="#dashboard-menu:replace">
      <header class="workspace-head">
        <div>
          <h1 tabindex="-1" data-page-heading class="font-bold"><c:out value="${pageTitle}"/></h1>
          <c:if test="${focusedRecord}"><p class="mt-2 font-semibold wrap-anywhere" data-no-translate><c:out value="${p.number}"/>　<c:out value="${p.name}"/></p></c:if>
          <p class="mt-1 text-sm text-base-content/70">基準日 <time><c:out value="${record.today}" /></time></p>
        </div>
        <c:if test="${staffView}">
          <c:url var="backToDirectory" value="/app/academic/students">
            <c:forEach var="entry" items="${recordContext}">
              <c:if test="${entry.key != 'student'}"><c:param name="${entry.key}" value="${entry.value}" /></c:if>
            </c:forEach>
          </c:url>
          <a class="link inline-flex items-center gap-2 min-h-11 underline-offset-4" hx-target="#dashboard-page" href="<c:out value='${backToDirectory}' />">
            <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12H4m7-7-7 7 7 7"/></svg>
            生徒一覧に戻る
          </a>
        </c:if>
      </header>
      <c:if test="${fullRecord}"><%@ include file="me/profile.jspf" %></c:if>
      <div class="workspace-head">
        <form method="get" action="${meUrl}" id="student-year-form" hx-target="#student-year" hx-get="${meUrl}" hx-trigger="change, submit" class="flex flex-wrap items-center gap-2">
          <%@ include file="me/record-context.jspf" %>
          <label for="record-year" class="text-sm font-semibold">表示年度</label>
          <select id="record-year" name="year" class="select min-h-11 w-auto font-semibold tabular-nums" aria-controls="student-year">
            <c:forEach var="y" items="${record.years}">
              <option value="${y}" ${y == record.year ? 'selected' : ''}>${y}年度</option>
            </c:forEach>
          </select>
          <noscript><button class="btn">表示</button></noscript>
        </form>
        <c:if test="${fullRecord or param.section=='grades'}">
          <div class="flex flex-wrap gap-2">
          <c:url var="enrollmentUrl" value="/app/academic/enrollment"><c:param name="student" value="${staffStudentId}" /></c:url>
          <a class="btn" hx-target="#dashboard-page" href="<c:out value='${enrollmentUrl}' />">所属・履修</a>
          <c:if test="${fullRecord}">
          <c:url var="resumes" value="/app/documents/index"><c:param name="student" value="${staffStudentId}" /></c:url>
          <a class="btn" hx-target="#dashboard-page" href="<c:out value='${resumes}' />">履歴書</a>
          </c:if>
          </div>
        </c:if>
      </div>
      <jsp:include page="me/year.jsp" />
    </div>
  </c:otherwise>
</c:choose>
