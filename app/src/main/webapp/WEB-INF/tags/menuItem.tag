<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="url" required="true" %>
<%@ attribute name="menuKey" required="true" %>
<%@ attribute name="label" required="true" %>
<c:set var="active" value="${requestScope.activeMenu == menuKey}" />
<%@ attribute name="shortLabel" %>
<li>
    <a href="<c:url value='${url}'/>" data-menu-key="${menuKey}" data-index
       title="<c:out value='${label}'/>"
       ${active ? 'aria-current="page"' : ''}>
        <ui:menuIcon menuKey="${menuKey}" />
        <span class="dashboard-menu-label"><c:out value="${label}"/></span>
        <span class="dock-label"><c:out value="${empty shortLabel ? label : shortLabel}"/></span>
    </a>
</li>
