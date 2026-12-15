<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="scheduleUrl" value="/app/timetable/index"/>
<c:set var="tab" value="${schedule.tab}"/>
<div id="student-schedule" data-tab="${tab}" hx-boost="true"
     hx-target="#student-schedule" hx-swap="outerHTML settle:0ms show:none focus-scroll:false" hx-push-url="true">
  <header class="workspace-head">
    <h1 data-page-heading tabindex="-1">時間割</h1>
    <nav aria-label="表示期間" class="tabs tabs-box">
      <c:forEach var="option" items="${[['day','日別'],['week','週別'],['month','月別'],['year','年間']]}">
        <a id="schedule-${option[0]}" class="tab ${tab == option[0] ? 'tab-active' : ''}"
           aria-current="${tab == option[0] ? 'page' : 'false'}"
           href="${scheduleUrl}?tab=${option[0]}&amp;date=${schedule.date}">${option[1]}</a>
      </c:forEach>
    </nav>
  </header>
  <div class="schedule-toolbar">
    <span class="quiet truncate" data-no-translate><c:out value="${schedule.viewer}"/></span>
    <nav class="join schedule-period" aria-label="期間を移動">
      <c:if test="${not empty schedule.previous}">
        <a id="schedule-prev" class="btn btn-ghost join-item" rel="prev" aria-label="前の期間"
           href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.previous}">
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 5-7 7 7 7"/></svg>
        </a>
      </c:if>
      <c:choose>
        <c:when test="${tab == 'day'}">
          <form action="${scheduleUrl}" method="get" class="join-item">
            <input type="hidden" name="tab" value="day">
            <input class="input input-ghost schedule-date-input" aria-label="日付を指定" type="date"
                   name="date" id="schedule-date" value="${schedule.date}" min="1000-04-01" max="9999-03-31" required>
            <noscript><button class="btn">表示</button></noscript>
          </form>
        </c:when>
        <c:otherwise><span class="join-item">${schedule.getPeriodLabel()}</span></c:otherwise>
      </c:choose>
      <c:if test="${not empty schedule.next}">
        <a id="schedule-next" class="btn btn-ghost join-item" rel="next" aria-label="次の期間"
           href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.next}">
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m9 5 7 7-7 7"/></svg>
        </a>
      </c:if>
    </nav>
    <a id="schedule-today" class="btn btn-outline" href="${scheduleUrl}?tab=${tab}">今日</a>
  </div>
  <p class="alert alert-error alert-soft empty:hidden" role="alert" data-schedule-error></p>
  <c:if test="${tab != 'day'}">
    <div class="schedule-legend">
      <c:forEach var="legend" items="${[['OPEN','開校'],['HOLIDAY','休日'],['VACATION','長期休暇'],['CLOSED','休校'],['UNSET','未設定']]}">
        <span data-kind="${legend[0]}">${legend[1]}</span>
      </c:forEach>
      <c:if test="${tab != 'week'}"><span data-kind="SCHOOL">学校予定</span></c:if>
      <c:if test="${tab == 'week'}"><span data-kind="HR">朝HR</span><span data-kind="NORMAL">通常授業</span></c:if>
      <c:if test="${tab == 'month'}"><span data-kind="JOB">就職活動</span></c:if>
    </div>
  </c:if>
  <div class="schedule-surface" data-animate="schedule">
    <c:choose>
      <c:when test="${tab == 'year'}"><%@ include file="annual.jspf" %></c:when>
      <c:when test="${tab == 'month'}"><%@ include file="calendar.jspf" %></c:when>
      <c:otherwise><%@ include file="student-lessons.jspf" %></c:otherwise>
    </c:choose>
  </div>

  <%@ include file="dialog.jspf" %>
  <dialog id="lesson-dialog" class="modal workspace-dialog" aria-labelledby="lesson-title" hx-boost="false">
    <div class="modal-box">
      <header class="dialog-head">
        <h2 id="lesson-title">授業詳細</h2>
        <form method="dialog" hx-boost="false">
          <button class="btn btn-ghost btn-circle" aria-label="閉じる" autofocus>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"/></svg>
          </button>
        </form>
      </header>
      <div id="lesson-detail" aria-live="polite" aria-atomic="true"></div>
      <footer class="lesson-controls">
        <button type="button" class="btn btn-ghost" data-lesson-prev>
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 5-7 7 7 7"/></svg>
          <span>前の授業</span>
        </button>
        <span class="quiet" data-lesson-position></span>
        <button type="button" class="btn btn-ghost" data-lesson-next>
          <span>次の授業</span>
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m9 5 7 7-7 7"/></svg>
        </button>
      </footer>
    </div>
    <form method="dialog" class="modal-backdrop" hx-boost="false"><button tabindex="-1" aria-label="閉じる"></button></form>
  </dialog>
</div>
