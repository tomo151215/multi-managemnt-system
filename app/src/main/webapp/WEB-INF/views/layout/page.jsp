<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- 初回表示と HTMX 遷移で共有する本文。include 先は PageView の検証済み固定値。 --%>
<section id="dashboard-page" hx-history="false"
         data-active-menu="<c:out value='${activeMenu}' />"
         data-active-tab="<c:out value='${empty activeTab ? param.tab : activeTab}' />"
         data-page-title="<c:out value='${pageTitle}' />">
    <%@ include file="../shared/breadcrumbs.jspf" %>
    <c:if test="${not customPageHeading}">
        <h1 tabindex="-1" data-page-heading class="workspace-title">
            <c:out value="${pageTitle}" />
        </h1>
    </c:if>
    <jsp:include page="${pageContentView}" />
</section>
