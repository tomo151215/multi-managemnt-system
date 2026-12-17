<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="staff" value="${sessionScope.loginUser.accountType == 'STAFF'}"/>
<c:set var="tab" value="${requestScope.activeTab}"/>
<c:url var="jobs" value="${staff ? '/app/career/overview' : '/app/career/applications'}"/>
<nav class="tabs tabs-border flex-wrap ${tab == 'documents' ? '' : 'mb-6'}" aria-label="就職活動メニュー"
     hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-push-url="true" hx-sync="#dashboard-menu:replace">
    <a class="tab min-h-11 ${tab == 'overview' ? 'tab-active' : ''}" aria-current="${tab == 'overview' ? 'page' : 'false'}"
       href="${jobs}?tab=overview">${staff ? '進捗・統計' : '応募・選考'}</a>
    <c:set var="bookingTab" value="${staff ? 'teacher-reservation' : 'reservations'}"/>
    <a class="tab min-h-11 ${tab == bookingTab ? 'tab-active' : ''}"
       aria-current="${tab == bookingTab ? 'page' : 'false'}" href="${jobs}?tab=${bookingTab}">会場予約</a>
    <c:choose>
        <c:when test="${tab == 'documents'}">
            <span class="tab min-h-11 tab-active" aria-current="page">${staff ? '生徒の履歴書' : '履歴書・証明書'}</span>
        </c:when>
        <c:when test="${staff}">
            <a class="tab min-h-11" href="<c:url value='/app/academic/students'/>?section=documents">生徒の履歴書</a>
        </c:when>
        <c:otherwise>
            <a class="tab min-h-11" href="<c:url value='/app/documents/index'/>">履歴書・証明書</a>
        </c:otherwise>
    </c:choose>
</nav>
