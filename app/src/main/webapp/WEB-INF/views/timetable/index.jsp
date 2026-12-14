<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="scheduleUrl" value="/app/timetable/index" />
<c:set var="tab" value="${schedule.tab}"/>
<div class="space-y-5" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
     hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="workspace-head">
    <h1 data-page-heading tabindex="-1">時間割</h1>
    <nav aria-label="表示期間" class="tabs tabs-box">
      <c:forEach var="option" items="${[['day','日別'],['week','週別'],['month','月別'],['year','年間']]}">
        <a class="tab ${tab == option[0] ? 'tab-active' : ''}" aria-current="${tab == option[0] ? 'page' : 'false'}"
           href="${scheduleUrl}?tab=${option[0]}&amp;date=${schedule.date}&amp;scope=${schedule.scope}">${option[1]}</a>
      </c:forEach>
    </nav>
  </header>
  <div class="schedule-tools">
    <nav aria-label="期間を移動" class="join">
      <c:if test="${not empty schedule.previous}"><a aria-label="前の期間" class="btn join-item" rel="prev" href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.previous}&amp;scope=${schedule.scope}">‹</a></c:if>
      <c:choose>
        <c:when test="${tab=='day'}">
          <form action="${scheduleUrl}" method="get" class="period-label join-item">
            <input type="hidden" name="tab" value="day">
            <input type="hidden" name="scope" value="${schedule.scope}">
            <input aria-label="日付を指定" type="date" name="date" id="schedule-date" value="${schedule.date}" min="1000-04-01" max="9999-03-31" required>
            <noscript><button>表示</button></noscript>
          </form>
        </c:when>
        <c:otherwise><span class="join-item period-label px-2">${schedule.getPeriodLabel()}</span></c:otherwise>
      </c:choose>
      <c:if test="${not empty schedule.next}"><a aria-label="次の期間" class="btn join-item" rel="next" href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.next}&amp;scope=${schedule.scope}">›</a></c:if>
    </nav>
  </div>
  <c:if test="${schedule.staff}">
    <div class="workspace-head">
      <nav class="tabs tabs-border" aria-label="授業の表示対象">
        <c:forEach var="k" items="${['mine','all']}">
          <a class="tab ${schedule.scope==k?'tab-active':''}" href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.date}&amp;scope=${k}">${k=='mine'?'担当授業':'全コース'}</a>
        </c:forEach>
      </nav>
      <p class="quiet">就活予定は担任クラスのみ</p>
    </div>
  </c:if>
  <c:if test="${schedule.staff or tab=='month'}">
  <div class="schedule-legend">
    <c:if test="${schedule.staff}">    <c:forEach var="legend" items="${[['OPEN','開校日'],['HOLIDAY','休日'],['VACATION','休暇'],['CLOSED','休校'],['UNSET','未設定']]}">
      <span data-kind="${legend[0]}">${legend[1]}</span>
    </c:forEach></c:if>
    <c:if test="${tab!='year'}"><span data-kind="SCHOOL">学校行事</span><span data-kind="JOB">就職活動</span></c:if>
  </div>
  </c:if>
  <div data-schedule-view="${tab}" class="space-y-4">
    <c:choose>
      <c:when test="${tab == 'year'}"><%@ include file="annual.jspf" %></c:when>
      <c:when test="${tab == 'month'}"><%@ include file="calendar.jspf" %></c:when>
      <c:otherwise><%@ include file="weekly.jspf" %></c:otherwise>
    </c:choose>
  </div>
</div>
<%@ include file="dialog.jspf" %>
