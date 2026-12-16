<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="today" value="${schedule.days[0]}"/>
<c:set var="a" value="${record.attendance}"/>
<c:set var="g" value="${record.gradeSummary}"/>
<c:url var="scheduleUrl" value="/app/timetable/index"/>
<c:url var="careerUrl" value="/app/career/applications"/>
<c:url var="academicUrl" value="/app/academic/me"/>
<div class="portal-home workspace-stack" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="workspace-head home-title">
    <h1 data-page-heading tabindex="-1">ホーム</h1>
    <time datetime="${today.date}">${today.date} <span>${today.getWeekday()}曜日</span></time>
    <a class="home-link home-card-link" href="#student-card" hx-boost="false">学生証</a>
  </header>
  <div class="home-digest">
    <%@ include file="agenda.jspf" %>
    <div class="workspace-stack home-profile">
      <%@ include file="identity.jspf" %>
      <%@ include file="digest.jspf" %>
    </div>
  </div>
  <%@ include file="home-career.jspf" %>
  <%@ include file="home-academics.jspf" %>
  <%@ include file="home-qualifications.jspf" %>
</div>
