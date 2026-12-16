<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div id="staff-schedule" class="schedule-page" data-tab="${schedule.tab}" hx-boost="true"
     hx-target="#dashboard-page" hx-swap="outerHTML settle:0ms show:none focus-scroll:false" hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <%@ include file="schedule.jspf" %>
</div>
