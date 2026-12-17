<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="today" value="${schedule.days[0]}"/>
<c:set var="agenda" value="${today.agenda()}"/>
<div class="portal-home workspace-stack" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
     hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="workspace-head home-title staff-title">
    <h1 data-page-heading tabindex="-1"><c:out value="${pageTitle}"/></h1>
    <time id="staff-date" datetime="${today.date}">
      <svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
        <rect x="3" y="5" width="18" height="16" rx="3"/><path d="M7 3v4m10-4v4M3 10h18M8 15h3"/>
      </svg>
      ${today.date} <span>${today.getWeekday()}曜日</span>
    </time>
    <a class="home-link home-card-link" href="#staff-card" hx-boost="false">教職員証</a>
  </header>
  <div class="home-digest">
    <%@ include file="agenda.jspf" %>
    <%@ include file="staff-card.jspf" %>
  </div>
</div>
