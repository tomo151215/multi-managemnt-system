<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="currentTab" value="${empty param.tab ? 'index' : param.tab}" />
<c:url var="settingsUrl" value="/app/settings/index" />
<%@ include file="clock.jspf" %>
<c:url var="schoolUrl" value="/app/settings/school" />
<c:url var="planUrl" value="/app/settings/plan" />
<c:url var="editMasterUrl" value="/app/settings/master-edit" />
<div class="settings-page workspace-stack">
<%@ include file="tabs.jspf" %>
<c:choose>
    <c:when test="${currentTab == 'account'}">
        <div class="workspace-panel">
            <%@ include file="account.jspf" %>
        </div>
    </c:when>
    <c:otherwise>
        <c:set var="school" value="${settings.school}" />
        <c:if test="${not empty settingsNotice}">
            <p class="alert alert-success alert-soft" role="status"><c:out value="${settingsNotice}" />
                <c:if test="${not empty registeredYear}">
                    <a class="link" href="<c:url value='/app/timetable/index'/>?tab=year&amp;date=${registeredYear}-04-01">${registeredYear}年度のカレンダーを確認</a>
                </c:if>
            </p>
        </c:if>
        <c:if test="${not empty settingsError}">
            <p class="alert alert-error alert-soft" role="alert" tabindex="-1" autofocus><c:out value="${settingsError}" /></p>
        </c:if>
        <div class="workspace-panel">
        <c:choose>
            <c:when test="${currentTab == 'index'}"><%@ include file="school.jspf" %></c:when>
            <c:when test="${currentTab == 'certificate'}"><%@ include file="certificate.jspf" %></c:when>
            <c:when test="${currentTab == 'curriculum'}"><%@ include file="curriculum.jspf" %></c:when>
            <c:when test="${currentTab == 'classroom'}"><%@ include file="classroom.jspf" %></c:when>
            <c:when test="${currentTab == 'timetable'}"><%@ include file="timetable.jspf" %></c:when>
        </c:choose>
        <c:if test="${currentTab == 'index' or currentTab == 'certificate' or currentTab == 'classroom'}">
            <%@ include file="add.jspf" %>
        </c:if>
        <%@ include file="records.jspf" %>
        </div>
    </c:otherwise>
</c:choose>
</div>
