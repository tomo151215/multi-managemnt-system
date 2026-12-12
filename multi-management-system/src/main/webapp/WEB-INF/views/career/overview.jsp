<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="activeTab" value="${param.tab}" />

<%-- タブ切り替え --%>
<div class="tabs tabs-border" role="tablist">

    <a href="${pageContext.request.contextPath}/app/career/overview?tab=overview"
       class="tab ${activeTab ne 'teacher-reservation' ? 'tab-active' : ''}"
       role="tab"
       aria-selected="${activeTab ne 'teacher-reservation'}">
        就職活動・進捗・統計
    </a>

    <a href="${pageContext.request.contextPath}/app/career/overview?tab=teacher-reservation"
       class="tab ${activeTab eq 'teacher-reservation' ? 'tab-active' : ''}"
       role="tab"
       aria-selected="${activeTab eq 'teacher-reservation'}">
        校内会場予約
    </a>

</div>

<%-- 就職活動・進捗・統計画面 --%>
<c:if test="${activeTab ne 'teacher-reservation'}">
    <%@ include file="overview-content.jspf" %>
    <%@ include file="overview-modal.jspf" %>
</c:if>

<%-- 校内会場予約画面 --%>
<c:if test="${activeTab eq 'teacher-reservation'}">
    <%@ include file="teacher-reservation-content.jspf" %>
</c:if>
