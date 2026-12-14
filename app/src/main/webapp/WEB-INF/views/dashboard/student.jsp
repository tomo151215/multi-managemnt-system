<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="today" value="${schedule.days[0]}"/>
<div class="portal-home" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <header class="workspace-head">
    <h1 data-page-heading tabindex="-1">ホーム</h1>
    <time class="quiet" datetime="${today.date}">${today.getDateLabel()}</time>
  </header>
  <div class="home-digest">
    <%@ include file="identity.jspf" %>
    <section class="home-day">
      <header class="workspace-head">
        <h2>今日の予定</h2><strong class="ink" data-kind="${today.kind}"><c:out value="${today.holiday}"/></strong>
      </header>
      <c:forEach var="item" items="${today.items}"><p class="ink" data-kind="SCHOOL"><c:out value="${item.name}"/></p></c:forEach>
      <c:forEach var="job" items="${today.appointments}">
        <a class="home-event tone-chip" data-kind="JOB" href="<c:url value='/app/career/applications'/>?application=${job.application}">
          ${job.time}　<c:out value="${job.company}"/>　<c:out value="${job.getKindLabel()}"/> <c:out value="${job.place}"/>
        </a>
      </c:forEach>
      <c:if test="${not empty today.notice}"><p class="quiet"><c:out value="${today.notice}"/></p></c:if>
      <ol>
        <c:forEach var="lesson" items="${today.lessons}">
          <li data-kind="${lesson.kind}" data-start="${lesson.startsAt}" data-end="${lesson.endsAt}">
            <time>${lesson.startsAt}<small>${lesson.endsAt}</small></time>
            <span><strong><c:out value="${lesson.name}"/></strong><small><c:out value="${lesson.teacher}"/></small></span>
            <span><c:out value="${lesson.room}"/></span>
          </li>
        </c:forEach>
      </ol>
      <c:if test="${empty today.lessons and empty today.notice}"><p class="quiet">今日の授業はありません。</p></c:if>
    </section>
    <%@ include file="digest.jspf" %>
  </div>
</div>
