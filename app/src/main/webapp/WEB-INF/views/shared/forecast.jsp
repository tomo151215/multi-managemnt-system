<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div data-refresh-seconds="${forecast.refreshInSeconds}" data-stale="${forecast.stale}">
    <c:forEach var="day" items="${forecast.days}">
        <time datetime="<c:out value='${day.date}'/>" data-high="${day.high}" data-low="${day.low}"><c:out value="${day.telop}"/></time>
    </c:forEach>
</div>
