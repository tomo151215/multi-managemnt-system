<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="currentTab" value="${empty param.tab ? 'index' : param.tab}" />

<%-- タブ --%>
<%@ include file="settings-tabs.jspf" %>

<c:choose>
    <%-- 【1】「学校・年度」タブ（作成済み） --%>
    <c:when test="${currentTab == 'index'}">
        <%@ include file="settings-index.jspf" %>
    </c:when>

    <%-- 【2】「課程・評価」タブ --%>
    <c:when test="${currentTab == 'curriculum'}">
        <%@ include file="settings-curriculum.jspf" %>
    </c:when>

    <%-- 【3】「時間割・出欠」タブ --%>
    <c:when test="${currentTab == 'timetable'}">
        <%@ include file="settings-timetable.jspf" %>
    </c:when>

    <%-- 【4】「教室・座席」タブ --%>
    <c:when test="${currentTab == 'classroom'}">
        <%@ include file="settings-classroom.jspf" %>
    </c:when>

    <%-- 【5】「アカウント・人」タブ --%>
    <c:when test="${currentTab == 'account'}">
        <%@ include file="settings-account.jspf" %>
    </c:when>

    <%-- 【6】「証明書・資格」タブ --%>
    <c:when test="${currentTab == 'certificate'}">
        <%@ include file="settings-certificate.jspf" %>
    </c:when>
</c:choose>
