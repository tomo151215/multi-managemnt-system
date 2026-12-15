<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose>
    <c:when test="${not empty passwordError}"><span class="text-error"><c:out value="${passwordError}"/></span></c:when>
    <c:otherwise><span class="text-success">パスワードを変更しました。</span></c:otherwise>
</c:choose>
