<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="directoryUrl" value="/app/academic/students" />
<c:set var="termLabels" value="${['基準日の所属','前期','後期']}" />
<c:set var="studentStates" value="${{'ENROLLED':'在籍','LEAVE':'休学','WITHDRAWN':'退学','GRADUATED':'卒業','UNASSIGNED':'所属未登録','UPCOMING':'履修開始前'}}" />
<section class="student-info-page space-y-6" hx-boost="true" hx-target="#dashboard-page"
         hx-push-url="true" hx-swap="outerHTML show:top" hx-sync="#dashboard-menu:replace">
  <c:choose>
    <c:when test="${removalResult!=null and removalResult==0}"><p class="alert alert-success alert-soft" role="status">本人の記録を削除しました。</p></c:when>
    <c:when test="${removalResult>0}"><p class="alert alert-warning" role="alert">DBの削除は完了しました。隔離中の写真${removalResult}件を削除できませんでした。写真保存先の復旧手順を確認してください。</p></c:when>
  </c:choose>
  <c:if test="${param.section=='qualifications'}">
    <div class="workspace-head"><p class="quiet">受験履歴を確認・登録する生徒を選んでください。</p>
      <a class="btn" href="<c:url value='/app/settings/index'/>?tab=certificate">資格マスター</a>
    </div>
  </c:if>
  <c:if test="${param.section=='documents'}"><p class="quiet">履歴書を確認する生徒を選んでください。</p></c:if>
  <%@ include file="students/filters.jspf" %>
  <%@ include file="students/list.jspf" %>
</section>
