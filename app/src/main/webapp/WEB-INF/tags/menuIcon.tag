<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ attribute name="menuKey" required="true" %>
<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"
     stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
    <c:choose>
        <c:when test="${menuKey == 'qualifications'}">
            <path class="award-ribbon" d="m8 14-2 8 6-3 6 3-2-8"/>
            <circle cx="12" cy="9" r="6.5"/>
            <path class="award-check" pathLength="1" d="m9 9 2 2 4-4"/>
        </c:when>
        <c:when test="${menuKey == 'home'}">
            <path d="m3 10 9-7 9 7M5 9v12h14V9M9 21v-9h6v9"/>
            <path class="home-door" d="M9 12h6v9H9Z" fill="var(--icon-face)"/>
        </c:when>
        <c:when test="${menuKey == 'academic'}">
            <path d="M12 5v16M12 5C9 3 5 3 2 4v15c3-1 7-1 10 2M12 5c3-2 7-2 10-1v15c-3-1-7-1-10 2"/>
            <path class="book-page" d="M12 5c3-2 7-2 10-1v15c-3-1-7-1-10 2Z" fill="var(--icon-face)"/>
        </c:when>
        <c:when test="${menuKey == 'career'}">
            <rect x="3" y="7" width="18" height="14" rx="2"/>
            <path d="M8 7V5a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
            <g class="bag-lid">
                <path d="M3 9q0-2 2-2h14q2 0 2 2v3a20 20 0 0 1-18 0Z" fill="var(--icon-face)"/>
                <path d="M12 12v3"/>
            </g>
        </c:when>
        <c:when test="${menuKey == 'attendance'}">
            <path d="M9 4H5a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h13a2 2 0 0 0 2-2v-7"/>
            <path class="attendance-check" pathLength="1" d="m8 11 4 4L21 4"/>
        </c:when>
        <c:when test="${menuKey == 'timetable'}">
            <rect x="3" y="5" width="18" height="16" rx="2"/>
            <path d="M7 3v4M17 3v4M3 10h18"/>
            <path d="M8 14h2M14 14h2M8 18h2M14 18h2"/>
            <g class="calendar-sheet">
                <path d="M3 10h18v9q0 2-2 2H5q-2 0-2-2Z" fill="var(--icon-face)"/>
                <path class="calendar-dates" d="M8 14h2M14 14h2M8 18h2M14 18h2"/>
            </g>
        </c:when>
        <c:when test="${menuKey == 'grades'}">
            <path d="M3 3v18h18"/>
            <path class="grade-arrow" d="m6 15 5-5 4 3 6-8M16 5h5v5"/>
        </c:when>
        <c:when test="${menuKey == 'settings'}">
            <g class="slider-top">
                <path d="M4 7h16" stroke-dasharray="20 6 20" stroke-dashoffset="17"/>
                <circle fill="var(--icon-face)" cx="10" cy="7" r="3"/>
            </g>
            <g class="slider-bottom">
                <path d="M4 17h16" stroke-dasharray="20 6 20" stroke-dashoffset="13"/>
                <circle fill="var(--icon-face)" cx="14" cy="17" r="3"/>
            </g>
        </c:when>
    </c:choose>
</svg>
