<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<fmt:setLocale value="ja_JP" />
<c:url var="gradeUrl" value="/app/grades/index" />
<c:set var="editing" value="${filters.tab == 'registration'}" />
<c:set var="periods" value="${['すべて','前期','後期','年間']}" />
<c:set var="states" value="${{'PUBLIC':'公開中','PRIVATE':'非公開','MISSING':'未入力','INCOMPLETE':'設定未完了','UNAVAILABLE':'算出不可'}}" />
<c:set var="sorts" value="${{'number':'学籍番号順','kana':'ふりがな順','term':'学期順','subject':'科目名順','high':'点数が高い順','low':'点数が低い順','band':'年間評価順'}}" />
<%-- GradeEdit と同じ範囲・小数桁で、入力値を失う前に誤りを知らせる。 --%>
<c:set var="scorePattern" value="(?:0?[0-9]{1,2}(?:[.][0-9]{1,30})?|100(?:[.]0{1,30})?)" />
<c:set var="scoreHint" value="0〜100の数値を入力してください。小数は30桁までです。" />
<section class="workspace-stack staff-grades" hx-boost="true" hx-target="#dashboard-page" hx-push-url="true" hx-swap="outerHTML show:none">
  <nav class="workspace-head" aria-label="成績管理">
    <div class="tabs tabs-border">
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
         aria-current="${tab == filters.tab ? 'page' : 'false'}">${tab == 'index' ? '成績一覧' : '成績登録・訂正'}</a>
    </c:forEach>
    </div>
    <a class="link ink text-sm font-semibold underline-offset-4" href="<c:url value='/app/academic/students'/>?section=grades">生徒別の履修・成績</a>
  </nav>
  <c:if test="${saved}"><p role="status" class="ink rounded-field border-s-4 border-current bg-success/10 px-3 py-2 font-semibold" data-kind="OPEN">評価点と公開状況を保存しました。</p></c:if>
  <%@ include file="filters.jspf" %>
  <div>
  <header class="mb-3 space-y-1">
    <div class="workspace-head">
      <h2 class="flex flex-wrap gap-x-3"><span>${filters.year}年度</span><span>${filters.term == 0 ? (editing ? '前期・後期' : '前期・後期・年間') : periods[filters.term]}</span></h2>
      <p class="quiet"><span>このページの件数</span> <b>${fn:length(results.rows)}</b></p>
    </div>
    <c:if test="${not empty results.rows}">
      <p class="${editing ? 'border-s-4 border-warning ps-3 text-sm font-medium' : 'quiet'}">${editing ? '1行ずつ保存してください。公開すると、訂正した点数もすぐに本人に表示されます。' : '科目平均・順位・偏差値は、同じ年度・期間・科目の非公開を含む保存済みの点数で計算します。'}</p>
    </c:if>
  </header>
  <c:choose>
    <c:when test="${empty results.rows}">
      <div class="workspace-panel flex flex-wrap items-center justify-between gap-2">
        <p role="status">該当する履修・成績はありません。年度や検索条件を変更してください。</p>
        <a class="btn" href="${gradeUrl}?tab=${filters.tab}">絞り込みを解除</a>
      </div>
    </c:when>
    <c:otherwise><%@ include file="rows.jspf" %></c:otherwise>
  </c:choose>
  </div>
  <c:if test="${filters.page > 1 or results.more}">
    <nav aria-label="成績一覧のページ" class="flex items-center justify-end gap-3">
      <c:forEach var="step" items="${[-1,0,1]}">
        <c:choose>
          <c:when test="${step == 0}"><span class="text-sm tabular-nums" aria-current="page">${filters.page} <span>ページ</span></span></c:when>
          <c:when test="${step < 0 and filters.page > 1 or step > 0 and results.more}">
            <c:url var="destination" value="/app/grades/index">
              <c:param name="page" value="${filters.page + step}" />
              <c:forEach var="entry" items="${gradeContext}">
                <c:if test="${entry.key != 'page'}"><c:param name="${entry.key}" value="${entry.value}" /></c:if>
              </c:forEach>
            </c:url>
            <a class="btn btn-outline" href="<c:out value='${destination}' />">${step < 0 ? '前へ' : '次へ'}</a>
          </c:when>
        </c:choose>
      </c:forEach>
    </nav>
  </c:if>
</section>
