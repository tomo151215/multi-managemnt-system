
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%--
    HTTP応答可能な本文JSP。
    全体表示時にもこの同じJSPをincludeします。
--%>

<c:set var="activeTab" value="${param.tab}" />

<section id="dashboard-page"
         class="foundation-page foundation-grades"
         data-active-menu="grades"
         data-page-title="<c:out value='${pageTitle}' />"
         hx-history="false">

    <header class="foundation-heading">
        <div>
            <p class="text-sm text-base-content/60">Campus One</p>
            <h1 tabindex="-1"
                data-page-heading
                class="mt-2 text-2xl font-bold">
                <c:out value="${pageTitle}" />
            </h1>
        </div>
        <span class="badge badge-outline">準備中</span>
    </header>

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

</section>
