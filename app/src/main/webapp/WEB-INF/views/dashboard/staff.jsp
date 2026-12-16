<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="today" value="${schedule.days[0]}"/>
<c:set var="agenda" value="${today.agenda()}"/>
<c:url var="scheduleUrl" value="/app/timetable/index"/>
<c:url var="careerUrl" value="/app/career/overview"/>
<c:url var="settingsUrl" value="/app/settings/index"/>
<div class="portal-home workspace-stack" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
     hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="workspace-head home-title staff-title">
    <h1 data-page-heading tabindex="-1"><c:out value="${pageTitle}"/></h1>
    <time datetime="${today.date}">${today.date} <span>${today.getWeekday()}曜日</span></time>
    <a class="home-link home-card-link" href="#staff-actions" hx-boost="false">業務メニュー</a>
  </header>
  <div class="home-digest">
    <%@ include file="agenda.jspf" %>
    <nav class="workspace-panel staff-actions" id="staff-actions" aria-labelledby="staff-actions-title"
         tabindex="-1" data-animate="home-section">
      <header class="workspace-head">
        <h2 id="staff-actions-title">業務メニュー</h2>
        <span class="quiet" data-no-translate><c:out value="${schedule.viewer}"/></span>
      </header>
      <ul class="menu w-full p-0">
        <li><a href="<c:url value='/app/attendance/index'/>?tab=classes&amp;date=${today.date}">
          <ui:menuIcon menuKey="attendance"/>
          <span><strong>出欠を入力</strong><small class="quiet">授業ごとに出欠を記録・確定</small></span>
        </a></li>
        <li><a href="<c:url value='/app/academic/students'/>">
          <ui:menuIcon menuKey="academic"/>
          <span><strong>生徒情報</strong><small class="quiet">生徒要録・履修・成績・資格</small></span>
        </a></li>
        <li><a href="${settingsUrl}">
          <ui:menuIcon menuKey="settings"/>
          <span><strong>学校設定</strong><small class="quiet">年度・教育課程・アカウント</small></span>
        </a></li>
      </ul>
    </nav>
  </div>
</div>
