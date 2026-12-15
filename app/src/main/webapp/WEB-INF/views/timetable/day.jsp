<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="scheduleUrl" value="/app/timetable/index"/>
<c:set var="inDialog" value="true"/>
<c:set var="tab" value="day"/>
<c:choose>
  <c:when test="${schedule.staff}"><%@ include file="weekly.jspf" %></c:when>
  <c:otherwise><%@ include file="student-lessons.jspf" %></c:otherwise>
</c:choose>
