<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<fmt:setLocale value="ja_JP" />
<c:url scope="request" var="meUrl" value="/app/academic/me" />
<c:set scope="request" var="p" value="${record.profile}" />
<c:set scope="request" var="a" value="${record.attendance}" />
<c:set scope="request" var="statusLabels" value="${{'PRESENT':'出席','EXCUSED':'公欠','LATE':'遅刻','EARLY':'早退','ABSENT':'欠席','UNCONFIRMED':'未確定'}}" />
<c:set scope="request" var="periods" value="${['全期間','前期','後期','年間']}" />
<c:set scope="request" var="attendanceColors" value="${{'PRESENT':'positive','EXCUSED':'info','LATE':'warning','EARLY':'violet','ABSENT':'negative','UNCONFIRMED':'muted'}}" />
<c:set var="partial" value="${header['HX-Request'] == 'true' and header['HX-History-Restore-Request'] != 'true' ? header['HX-Target'] : ''}" />
<c:choose>
  <c:when test="${partial == 'student-results'}"><jsp:include page="me-results.jsp" /></c:when>
    <c:when test="${partial == 'student-tabs'}"><jsp:include page="me-tabs.jsp" /></c:when>
      <c:when test="${partial == 'student-year'}"><jsp:include page="me-year.jsp" /></c:when>
        <c:otherwise>
          <section id="dashboard-page" class="foundation-page foundation-academic student-info-page space-y-5 pb-8"
          data-active-menu="academic" data-page-title="生徒情報" hx-history="false"
          hx-boost="true" hx-swap="outerHTML show:none focus-scroll:false"
          hx-push-url="true" hx-sync="#dashboard-menu:replace">
          <header class="flex flex-wrap items-end justify-between gap-3">
            <div>
              <h1 tabindex="-1" data-page-heading class="text-3xl font-bold tracking-tight">生徒情報</h1>
              <p class="mt-1 text-sm text-base-content/70">基準日 <time><c:out value="${record.today}" /></time></p>
            </div>
            <form method="get" action="${meUrl}" id="student-year-form" hx-target="#student-year" hx-get="${meUrl}" hx-trigger="change, submit" class="flex flex-wrap items-center gap-2">
              <label for="record-year" class="text-sm font-semibold">表示年度</label>
              <select id="record-year" name="year" class="select select-sm w-auto">
                <c:forEach var="y" items="${record.years}">
                  <option value="${y}" ${y == record.year ? 'selected' : ''}>${y}年度</option>
                </c:forEach>
              </select>
              <button class="btn btn-sm btn-primary">表示</button>
            </form>
          </header>
          <%@ include file="me-content.jspf" %>
          <jsp:include page="me-year.jsp" />
        </section>
      </c:otherwise>
    </c:choose>
