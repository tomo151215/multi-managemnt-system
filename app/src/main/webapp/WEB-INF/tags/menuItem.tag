<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="url" required="true" %>
<%@ attribute name="menuKey" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="items" type="java.util.List" %>
<c:set var="active" value="${requestScope.activeMenu == menuKey}" />
<c:set var="selectedTab" value="${empty requestScope.activeTab ? param.tab : requestScope.activeTab}" />
<li>
    <c:choose>
        <c:when test="${empty items}">
            <a href="<c:url value='${url}' />" data-menu-key="${menuKey}"
               aria-label="<c:out value='${label}' />" title="<c:out value='${label}' />"
               <c:if test="${active}">aria-current="page"</c:if>>
                <ui:menuIcon menuKey="${menuKey}" />
                <span class="dashboard-menu-label"><c:out value="${label}" /></span>
            </a>
        </c:when>
        <c:otherwise>
            <details <c:if test="${active}">open</c:if>>
                <summary title="<c:out value='${label}' />" aria-label="<c:out value='${label}' />">
                    <ui:menuIcon menuKey="${menuKey}" />
                    <span class="dashboard-menu-label"><c:out value="${label}" /></span>
                </summary>
                <ul class="dashboard-submenu menu menu-sm">
                    <c:forEach var="item" items="${items}" varStatus="row">
                        <c:url var="target" value="${url}"><c:param name="tab" value="${item[0]}" /></c:url>
                        <li>
                            <a href="<c:out value='${target}' />" data-menu-key="${menuKey}" data-tab="${item[0]}"
                               <c:if test="${active and (selectedTab == item[0] or (empty selectedTab and row.first))}">aria-current="page"</c:if>>
                                <c:out value="${item[1]}" />
                            </a>
                        </li>
                    </c:forEach>
                </ul>
            </details>
        </c:otherwise>
    </c:choose>
</li>
