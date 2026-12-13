<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="url" required="true" %>
<%@ attribute name="menuKey" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="items" type="java.util.List" %>
<c:set var="active" value="${requestScope.activeMenu == menuKey}" />
<c:set var="selectedTab" value="${empty requestScope.activeTab ? param.tab : requestScope.activeTab}" />
<%@ attribute name="shortLabel" %>
<c:set var="mainLink">
    <a href="<c:url value='${url}'/>" data-menu-key="${menuKey}" data-index
       aria-label="<c:out value='${label}'/>" title="<c:out value='${label}'/>"
       ${active and empty items ? 'aria-current="page"' : ''}>
        <ui:menuIcon menuKey="${menuKey}" />
        <span class="dashboard-menu-label"><c:out value="${label}"/></span>
        <span class="dock-label"><c:out value="${empty shortLabel ? label : shortLabel}"/></span>
    </a>
</c:set>
<li>
    <c:choose>
        <c:when test="${empty items}">${mainLink}</c:when>
        <c:otherwise>
            <details ${active ? 'open' : ''}>
                <summary aria-label="${label}の子メニュー">${mainLink}</summary>
                <ul class="dashboard-submenu menu menu-sm">
                    <c:forEach var="item" items="${items}" varStatus="row">
                        <c:choose>
                            <c:when test="${item.size() > 2}"><c:url var="target" value="${item[2]}"/></c:when>
                            <c:otherwise><c:url var="target" value="${url}"><c:param name="tab" value="${item[0]}"/></c:url></c:otherwise>
                        </c:choose>
                        <li><a href="<c:out value='${target}'/>" data-menu-key="${menuKey}" data-tab="${item[0]}"
                               ${active and (selectedTab == item[0] or (empty selectedTab and row.first)) ? 'aria-current="page"' : ''}>
                            <c:out value="${item[1]}"/>
                        </a></li>
                    </c:forEach>
                </ul>
            </details>
        </c:otherwise>
    </c:choose>
</li>
