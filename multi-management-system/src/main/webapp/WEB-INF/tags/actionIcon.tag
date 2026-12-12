<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ attribute name="name" required="true" %>
<svg class="icon-${name} ${name == 'logout' ? 'size-5' : 'size-4'}" viewBox="0 0 24 24"
     fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"
     stroke-linejoin="round" aria-hidden="true">
    <c:choose>
        <c:when test="${name == 'sun'}">
            <circle cx="12" cy="12" r="4"/>
            <path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5 19 19M5 19l1.5-1.5M17.5 6.5 19 5"/>
        </c:when>
        <c:when test="${name == 'moon'}">
            <path class="crescent" d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/>
            <path class="moon-stars" fill="currentColor" stroke="none"
                  d="M17 0l1 3 3 1-3 1-1 3-1-3-3-1 3-1ZM22 6l.6 1.4L24 8l-1.4.6L22 10l-.6-1.4L20 8l1.4-.6Z"/>
        </c:when>
        <c:when test="${name == 'logout'}">
            <path d="M9 4H4v16h5"/>
            <path class="logout-arrow" d="M9 12h12m-4-4 4 4-4 4"/>
        </c:when>
    </c:choose>
</svg>
