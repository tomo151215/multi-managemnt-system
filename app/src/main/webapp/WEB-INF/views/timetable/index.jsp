<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="scheduleUrl" value="/app/timetable/index" />
<c:set var="tab" value="${schedule.tab}"/>
<c:set var="periodNames" value="${{'day':'日','week':'週','month':'月'}}"/>
<div class="space-y-5" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
     hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="flex flex-wrap items-center justify-between gap-3">
    <h1 data-page-heading tabindex="-1" class="text-2xl font-bold tracking-tight">時間割・年間日程</h1>
    <nav aria-label="表示期間" class="tabs tabs-box">
      <c:forEach var="key" items="${['day','week','month']}">
        <a class="tab px-5 font-semibold ${tab == key ? 'tab-active' : ''}" aria-current="${tab == key ? 'page' : 'false'}"
           href="${scheduleUrl}?tab=${key}&amp;date=${schedule.date}&amp;scope=${schedule.scope}">${periodNames[key]}別</a>
      </c:forEach>
    </nav>
  </header>
  <div class="flex flex-wrap items-center justify-between gap-3">
    <nav aria-label="日付を移動" class="flex flex-wrap items-center gap-1">
      <c:if test="${not empty schedule.previous}">
        <a class="btn btn-ghost" href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.previous}&amp;scope=${schedule.scope}">前${periodNames[tab]}</a>
      </c:if>
      <a class="btn" href="${scheduleUrl}?tab=${tab}&amp;scope=${schedule.scope}">${tab == 'day' ? '今日' : tab == 'week' ? '今週' : '今月'}</a>
      <c:if test="${not empty schedule.next}">
        <a class="btn btn-ghost" href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.next}&amp;scope=${schedule.scope}">翌${periodNames[tab]}</a>
      </c:if>
    </nav>
    <form method="get" action="${scheduleUrl}" class="flex flex-wrap items-center gap-2">
      <input type="hidden" name="tab" value="${tab}">
      <input type="hidden" name="scope" value="${schedule.scope}">
      <label for="schedule-date" class="text-sm font-semibold">日付</label>
      <input class="input w-auto" type="date" name="date" id="schedule-date" value="${schedule.date}" min="1000-04-01" max="9999-03-31" required>
      <button type="submit" class="btn">表示</button>
    </form>
  </div>
  <div class="flex flex-wrap items-center justify-between gap-3">
    <c:if test="${tab != 'day'}"><h2 class="text-lg font-bold tabular-nums"><c:out value="${schedule.getPeriodLabel()}"/></h2></c:if>
    <c:choose>
      <c:when test="${tab == 'month'}"><p class="text-sm text-base-content/75">${schedule.days[0].getSchoolYear()}年度の学校共通日程</p></c:when>
      <c:when test="${schedule.staff}">
        <nav aria-label="授業の表示対象" class="tabs tabs-border">
          <a class="tab font-semibold ${schedule.scope == 'mine' ? 'tab-active' : ''}" aria-current="${schedule.scope == 'mine' ? 'page' : 'false'}"
             href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.date}&amp;scope=mine">自分の担当</a>
          <a class="tab font-semibold ${schedule.scope == 'all' ? 'tab-active' : ''}" aria-current="${schedule.scope == 'all' ? 'page' : 'false'}"
             href="${scheduleUrl}?tab=${tab}&amp;date=${schedule.date}&amp;scope=all">全コース</a>
        </nav>
      </c:when>
      <c:otherwise><p class="break-all text-sm text-base-content/75"><c:out value="${schedule.viewer}"/>さんの履修授業</p></c:otherwise>
    </c:choose>
  </div>
  <c:choose>
    <c:when test="${tab == 'month'}"><%@ include file="calendar.jspf" %></c:when>
    <c:otherwise><%@ include file="weekly.jspf" %></c:otherwise>
  </c:choose>
</div>
