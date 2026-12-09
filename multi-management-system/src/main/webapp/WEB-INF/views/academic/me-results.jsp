<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div id="student-results" class="space-y-3" hx-target="#student-results" aria-live="polite">
  <c:choose>
    <c:when test="${filters.tab == 'attendance'}"><%@ include file="me-results-attendance.jspf" %></c:when>
    <c:when test="${filters.tab == 'grades'}"><%@ include file="me-results-grades.jspf" %></c:when>
  </c:choose>
</div>
