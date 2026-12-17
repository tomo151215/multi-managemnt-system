<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="../shared/head.jspf" %>
<c:url var="logoutUrl" value="/app/auth/logout" />
<div id="dashboard-shell" class="dashboard-shell" hx-history="false"
     data-account="${sessionScope.loginUser.accountType}">
    <a class="dashboard-skip btn" href="#main-content">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M5 4v10h14m-5-5 5 5-5 5"/>
        </svg>
        <span>本文へ移動</span>
    </a>
    <%@ include file="../shared/sidebar.jspf" %>
    <%@ include file="../shared/dashboard-header.jspf" %>
    <%@ include file="../auth/password.jspf" %>
    <main id="main-content" class="dashboard-content" tabindex="-1" hx-history-elt>
        <jsp:include page="page.jsp" />
    </main>
    <div id="dashboard-loading" role="status" hidden>
        <span class="loading loading-spinner loading-sm" aria-hidden="true"></span>
        <span>読み込み中</span>
    </div>
</div>
<%@ include file="../shared/dashboard-scripts.jspf" %>
</body>
</html>
