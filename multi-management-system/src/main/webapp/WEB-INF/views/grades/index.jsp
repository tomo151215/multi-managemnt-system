<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="activeTab" value="${param.tab}" />

<%-- タブ切り替え --%>
<div class="tabs tabs-border" role="tablist">

    <a href="${pageContext.request.contextPath}/app/grades/index?tab=index"
       class="tab ${activeTab ne 'registration' ? 'tab-active' : ''}"
       role="tab"
       aria-selected="${activeTab ne 'registration'}">
        成績閲覧
    </a>

    <a href="${pageContext.request.contextPath}/app/grades/index?tab=registration"
       class="tab ${activeTab eq 'registration' ? 'tab-active' : ''}"
       role="tab"
       aria-selected="${activeTab eq 'registration'}">
        成績訂正
    </a>

</div>

<%-- 成績閲覧画面 --%>
<c:if test="${activeTab ne 'registration'}">
    <%@ include file="index-content.jspf" %>
    <%@ include file="index-modal.jspf" %>
</c:if>

<%-- 成績訂正画面 --%>
<c:if test="${activeTab eq 'registration'}">
    <%@ include file="registration-content.jspf" %>
</c:if>
