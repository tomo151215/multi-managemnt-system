<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:forEach var="choice" items="${choices}">
    <label>
        <input type="radio" name="room" value="${choice.room}" class="radio radio-sm radio-primary" required>
        <strong><c:out value="${choice.name}"/></strong>
        <small>空き ${choice.start} 〜 ${choice.end}</small>
    </label>
</c:forEach>
