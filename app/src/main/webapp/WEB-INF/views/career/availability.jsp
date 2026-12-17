<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:forEach var="choice" items="${choices}">
    <label class="min-h-11 cursor-pointer has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-primary motion-safe:transition-transform motion-safe:duration-100 motion-safe:active:scale-[.98]">
        <input type="radio" name="room" value="${choice.room}" class="radio radio-sm radio-primary" required>
        <strong class="wrap-anywhere" data-no-translate><c:out value="${choice.name}"/></strong>
        <small class="tabular-nums"><span>空き</span> ${choice.start} 〜 ${choice.end}</small>
    </label>
</c:forEach>
