<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="ja_JP" />
<c:url var="gradeUrl" value="/app/grades/index" />
<c:set var="editing" value="${filters.tab == 'registration'}" />
<c:set var="periods" value="${['すべて','前期','後期','年間']}" />
<c:set var="states" value="${{'PUBLIC':'公開中','PRIVATE':'非公開','MISSING':'未入力','INCOMPLETE':'設定未完了','UNAVAILABLE':'算出不可'}}" />
<c:set var="sorts" value="${{'number':'学籍番号順','kana':'ふりがな順','term':'学期順','subject':'科目名順','high':'点数が高い順','low':'点数が低い順','band':'年間評価順'}}" />
<section class="space-y-5" hx-boost="true" hx-target="#dashboard-page" hx-push-url="true" hx-swap="outerHTML show:top">
  <nav class="tabs tabs-border flex-wrap" aria-label="成績管理">
    <c:forEach var="tab" items="${['index','registration']}">
      <c:url var="tabUrl" value="/app/grades/index">
        <c:param name="tab" value="${tab}" />
        <c:forEach var="entry" items="${gradeContext}">
          <c:if test="${entry.key != 'tab' and entry.key != 'page' and !(entry.key == 'term' and filters.term == 3)
                and !(entry.key == 'state' and (filters.state == 'UNAVAILABLE' or filters.state == 'INCOMPLETE'))}">
            <c:param name="${entry.key}" value="${entry.value}" />
          </c:if>
        </c:forEach>
      </c:url>
      <a href="<c:out value='${tabUrl}' />" class="tab font-semibold ${tab == filters.tab ? 'tab-active' : ''}"
         aria-current="${tab == filters.tab ? 'page' : 'false'}">${tab == 'index' ? '成績閲覧' : '成績登録・訂正'}</a>
    </c:forEach>
    <a class="tab font-semibold" href="<c:url value='/app/academic/students'/>?section=grades">生徒別の履修・成績</a>
  </nav>
  <c:if test="${saved}"><p role="status" class="alert alert-success">評価点と公開状況を保存しました。</p></c:if>
  <%@ include file="filters.jspf" %>
  <header class="space-y-1">
    <h2 class="text-lg font-bold">${filters.year}年度　${filters.term == 0 ? (editing ? '前期・後期' : '前期・後期・年間') : periods[filters.term]}</h2>
    <p class="text-sm text-base-content/80">${editing ? '保存は1件ずつ行います。公開中の点数を保存すると、生徒の画面にもすぐ反映されます。' : '科目平均・順位・偏差値は、同じ年度・期間・科目で保存された非公開の点数も含めて計算します。'}</p>
  </header>
  <c:choose>
    <c:when test="${empty results.rows}">
      <p role="status" class="rounded-box border border-base-300 p-6">該当する履修・成績はありません。年度や検索条件を変更してください。</p>
    </c:when>
    <c:otherwise><%@ include file="rows.jspf" %></c:otherwise>
  </c:choose>
  <c:if test="${filters.page > 1 or results.more}">
    <nav aria-label="成績一覧のページ" class="flex items-center justify-end gap-3">
      <c:forEach var="step" items="${[-1,0,1]}">
        <c:choose>
          <c:when test="${step == 0}"><span class="text-sm">${filters.page} ページ</span></c:when>
          <c:when test="${step < 0 and filters.page > 1 or step > 0 and results.more}">
            <c:url var="destination" value="/app/grades/index">
              <c:param name="page" value="${filters.page + step}" />
              <c:forEach var="entry" items="${gradeContext}">
                <c:if test="${entry.key != 'page'}"><c:param name="${entry.key}" value="${entry.value}" /></c:if>
              </c:forEach>
            </c:url>
            <a class="btn btn-sm btn-outline" href="<c:out value='${destination}' />">${step < 0 ? '前へ' : '次へ'}</a>
          </c:when>
        </c:choose>
      </c:forEach>
    </nav>
  </c:if>
</section>
