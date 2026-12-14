<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="../shared/head.jspf" %>
<c:url var="logoutUrl" value="/app/auth/logout" />
<div id="dashboard-shell" class="dashboard-shell" hx-history="false">
    <%@ include file="../shared/sidebar.jspf" %>
    <%@ include file="../shared/dashboard-header.jspf" %>
    <%@ include file="../auth/password.jspf" %>
    <main id="main-content" class="dashboard-content" hx-history-elt>
        <jsp:include page="page.jsp" />
    </main>
</div>
<%@ include file="../shared/dashboard-scripts.jspf" %>
</body>
</html>
