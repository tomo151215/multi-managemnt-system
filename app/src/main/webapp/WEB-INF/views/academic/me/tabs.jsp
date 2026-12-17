<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div id="student-tabs" class="learning" hx-target="#student-tabs">
  <input type="hidden" name="tab" form="student-year-form" value="<c:out value='${filters.tab}' />">
<c:set var="tabs" value="${['attendance','subjects','grades','qualifications']}" />
<c:set var="tabNames" value="${['出欠履歴','科目別コマ数','履修科目・成績','資格取得一覧']}" />
<c:if test="${fullRecord or filters.tab=='attendance' or filters.tab=='subjects'}">
<nav hx-target="${fullRecord?'#student-tabs':'#dashboard-page'}" aria-label="生徒情報の表示切替" class="tabs tabs-box grid w-full grid-cols-2 gap-1 ${fullRecord?'sm:grid-cols-4':'max-w-xl'}">
  <c:forEach var="key" items="${tabs}" varStatus="idx" end="${fullRecord?3:1}">
    <c:url var="tabUrl" value="${recordPath}">
      <c:forEach var="entry" items="${recordContext}"><c:param name="${entry.key}" value="${entry.value}" /></c:forEach>
      <c:param name="year" value="${record.year}" /><c:param name="tab" value="${key}" />
    </c:url>
    <a class="tab h-auto min-h-11 px-2 py-2 text-center leading-snug wrap-anywhere ${filters.tab == key ? 'tab-active font-bold text-base-content' : 'font-medium'}"
       href="<c:out value='${tabUrl}' />" aria-current="${filters.tab == key ? 'page' : 'false'}">${tabNames[idx.index]}</a>
  </c:forEach>
</nav>
</c:if>
<c:choose>
  <c:when test="${filters.tab == 'subjects'}"><%@ include file="subject-progress.jspf" %></c:when>
  <c:when test="${filters.tab == 'grades'}"><%@ include file="grades.jspf" %></c:when>
  <c:when test="${filters.tab == 'qualifications'}"><%@ include file="qualification-timeline.jspf" %></c:when>
  <c:otherwise><%@ include file="attendance.jspf" %></c:otherwise>
</c:choose>
</div>
