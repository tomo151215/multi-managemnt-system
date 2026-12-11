<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%--
    HTTP応答可能な本文JSP。
    全体表示時にもこの同じJSPをincludeします。
--%>

<c:set var="activeTab" value="${param.tab}" />

<section id="dashboard-page"
         class="foundation-page foundation-career"
         data-active-menu="career"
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

</section>