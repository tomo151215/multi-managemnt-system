<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="errorStatus" value="404" scope="request" />
<c:set var="errorMessage" value="アドレスを確認するか、メニューからページを選び直してください。" scope="request" />
<jsp:include page="error.jsp" />
