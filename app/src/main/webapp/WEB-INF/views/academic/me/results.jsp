<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div id="student-results" class="workspace-stack" hx-target="#student-results" aria-live="polite">
  <c:choose>
    <c:when test="${filters.tab == 'attendance'}"><%@ include file="results-attendance.jspf" %></c:when>
    <c:when test="${filters.tab == 'grades'}"><%@ include file="results-grades.jspf" %></c:when>
  </c:choose>
</div>
