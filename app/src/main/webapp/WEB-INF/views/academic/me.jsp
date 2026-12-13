<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<fmt:setLocale value="ja_JP" />
<c:set scope="request" var="staffView" value="${not empty staffStudentId}" />
<c:set scope="request" var="recordPath" value="${staffView ? '/app/academic/students' : '/app/academic/me'}" />
<c:url scope="request" var="meUrl" value="${recordPath}" />
<c:set scope="request" var="p" value="${record.profile}" />
<c:set scope="request" var="a" value="${record.attendance}" />
<c:set scope="request" var="statusLabels" value="${{'PRESENT':'出席','EXCUSED':'公欠','LATE':'遅刻','EARLY':'早退','ABSENT':'欠席','UNCONFIRMED':'未確定'}}" />
<c:set scope="request" var="periods" value="${['全期間','前期','後期','年間']}" />
<c:set scope="request" var="attendanceColors" value="${{'PRESENT':'positive','EXCUSED':'info','LATE':'warning','EARLY':'violet','ABSENT':'negative','UNCONFIRMED':'muted'}}" />
<c:choose>
  <c:when test="${partial == 'student-results'}"><jsp:include page="me/results.jsp" /></c:when>
  <c:when test="${partial == 'student-tabs'}"><jsp:include page="me/tabs.jsp" /></c:when>
  <c:when test="${partial == 'student-year'}"><jsp:include page="me/year.jsp" /></c:when>
  <c:otherwise>
    <div class="student-info-page space-y-5" hx-boost="true"
         hx-swap="outerHTML show:none focus-scroll:false" hx-push-url="true" hx-sync="#dashboard-menu:replace">
      <header class="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 tabindex="-1" data-page-heading class="text-3xl font-bold tracking-tight">${staffView ? '生徒個票' : '生徒情報'}</h1>
          <p class="mt-1 text-sm text-base-content/70">基準日 <time><c:out value="${record.today}" /></time></p>
        </div>
        <c:if test="${staffView}">
          <c:url var="backToDirectory" value="/app/academic/students">
            <c:forEach var="entry" items="${recordContext}">
              <c:if test="${entry.key != 'student'}"><c:param name="${entry.key}" value="${entry.value}" /></c:if>
            </c:forEach>
          </c:url>
          <a class="link underline-offset-4" hx-boost="false" href="<c:out value='${backToDirectory}' />">生徒一覧に戻る</a>
          <c:url var="enrollmentUrl" value="/app/academic/enrollment"><c:param name="student" value="${staffStudentId}" /></c:url>
          <a class="btn" hx-boost="false" href="<c:out value='${enrollmentUrl}' />">所属・履修</a>
          <c:url var="resumes" value="/app/documents/index"><c:param name="student" value="${staffStudentId}" /></c:url>
          <a class="btn" hx-boost="false" href="<c:out value='${resumes}' />">履歴書</a>
        </c:if>
        <form method="get" action="${meUrl}" id="student-year-form" hx-target="#student-year" hx-get="${meUrl}" hx-trigger="change, submit" class="flex flex-wrap items-center gap-2">
          <%@ include file="me/record-context.jspf" %>
          <label for="record-year" class="text-sm font-semibold">表示年度</label>
          <select id="record-year" name="year" class="select select-sm w-auto">
            <c:forEach var="y" items="${record.years}">
              <option value="${y}" ${y == record.year ? 'selected' : ''}>${y}年度</option>
            </c:forEach>
          </select>
          <button class="btn btn-sm btn-primary">表示</button>
        </form>
      </header>
      <%@ include file="me/profile.jspf" %>
      <c:if test="${staffView}"><%@ include file="contact.jspf" %></c:if>
      <jsp:include page="me/year.jsp" />
    </div>
  </c:otherwise>
</c:choose>
