<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="errorStatus" value="500" scope="request" />
<c:set var="errorMessage" value="保存中だった場合は、登録内容を確認してから再度お試しください。" scope="request" />
<jsp:include page="error.jsp" />
