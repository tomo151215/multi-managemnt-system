<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="change" value="${plan.change}"/>
<c:set var="states" value="${{'OPEN':'開校','HOLIDAY':'休日','CLOSED':'休校','VACATION':'長期休暇'}}"/>
<div class="max-w-2xl space-y-6">
  <dl class="grid grid-cols-[6rem_1fr] gap-4 border-y border-base-300 py-5 text-sm">
    <dt class="font-semibold">対象期間</dt>
    <dd class="tabular-nums">${change.first}<c:if test="${change.first != change.last}"> 〜 ${change.last}</c:if>（${change.dayCount()}日間）</dd>
    <dt class="font-semibold">開校状態</dt>
    <dd><c:out value="${states[change.kind]}" default="変更なし"/></dd>
    <c:if test="${not empty change.name}">
      <dt class="font-semibold">追加する予定</dt>
      <dd class="min-w-0 break-all"><c:out value="${change.itemKind}"/>　<c:out value="${change.name}"/></dd>
    </c:if>
  </dl>
  <c:if test="${change.closes()}">
    <p role="alert" class="alert alert-warning leading-6">未実績の授業 ${fn:length(plan.lessons)} 件を削除し、未開始の会場予約 ${fn:length(plan.bookings)} 件を取り消します。未実施の選考日時を維持し、会場を未定に戻します。予約者には自動通知されません。</p>
  </c:if>
  <form method="post" action="<c:url value='/app/timetable/calendar'/>" class="flex flex-wrap gap-3">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <input type="hidden" name="operation" value="confirm">
    <input type="hidden" name="token" value="<c:out value='${reviewToken}'/>">
    <button class="btn btn-primary" type="submit">この内容で確定する</button>
    <a class="btn btn-ghost" href="<c:url value='/app/timetable/index'/>?tab=month&amp;date=${change.first}">変更せず月表示に戻る</a>
  </form>
</div>
