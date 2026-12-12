<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="url" required="true" %>
<%@ attribute name="menuKey" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="items" type="java.util.List" %>
<%-- 親リンク自体を開閉操作に使い、HTMX の遷移先とキーボード操作を保つ。 --%>
<li>
    <a href="<c:url value='${url}' />" data-menu-key="${menuKey}"
       aria-label="<c:out value='${label}' />" title="<c:out value='${label}' />"
       <c:if test="${requestScope.activeMenu == menuKey}">aria-current="page"</c:if>
       <c:if test="${not empty items}">aria-expanded="false" aria-controls="submenu-${menuKey}"</c:if>>
        <ui:menuIcon menuKey="${menuKey}" />
        <span class="dashboard-menu-label"><c:out value="${label}" /></span>
    </a>
    <c:if test="${not empty items}">
        <ul id="submenu-${menuKey}" class="dashboard-submenu menu menu-sm" hidden>
            <c:forEach var="item" items="${items}">
                <li><span><c:out value="${item}" /></span></li>
            </c:forEach>
        </ul>
    </c:if>
</li>
