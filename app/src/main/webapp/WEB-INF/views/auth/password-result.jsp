<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose>
    <c:when test="${not empty passwordError}">
        <span class="flex items-start gap-2 text-error">
            <svg class="size-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linecap="round" stroke-width="2" aria-hidden="true">
                <circle cx="12" cy="12" r="9"/><path d="M12 7v6m0 4v-.1"/>
            </svg>
            <c:out value="${passwordError}"/>
        </span>
    </c:when>
    <c:otherwise>
        <span class="flex items-start gap-2 text-success">
            <svg class="size-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2" aria-hidden="true">
                <circle cx="12" cy="12" r="9"/><path d="m8 12 3 3 5-6"/>
            </svg>
            パスワードを変更しました。
        </span>
    </c:otherwise>
</c:choose>
