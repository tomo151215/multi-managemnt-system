<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="change" value="${plan.change}"/>
<c:set var="states" value="${{'OPEN':'開校','HOLIDAY':'休日','CLOSED':'休校','VACATION':'長期休暇'}}"/>
<div class="workspace-panel max-w-2xl space-y-5">
  <dl class="grid gap-x-4 gap-y-2 text-sm sm:grid-cols-[6rem_minmax(0,1fr)] sm:items-baseline sm:gap-y-4">
    <dt class="font-semibold">対象期間</dt>
    <dd class="font-semibold tabular-nums max-sm:mb-2"><time datetime="${change.first}">${change.first}</time><c:if test="${change.first != change.last}"> 〜 <time datetime="${change.last}">${change.last}</time></c:if><span class="inline-block">（${change.dayCount()} <span>日間</span>）</span></dd>
    <dt class="font-semibold">開校状態</dt>
    <dd class="font-bold max-sm:mb-2"><c:out value="${states[change.kind]}" default="変更なし"/></dd>
    <c:if test="${not empty change.name}">
      <dt class="font-semibold">追加する予定</dt>
      <dd class="min-w-0 break-all"><c:out value="${change.itemKind}"/>　<c:out value="${change.name}"/></dd>
    </c:if>
  </dl>
  <c:if test="${change.closes()}">
    <div id="calendar-impact" role="alert" class="alert alert-soft alert-warning">
      <div class="space-y-3 text-base-content">
        <strong>開校状態の変更による影響</strong>
        <ul class="space-y-2 tabular-nums">
          <li class="flex justify-between gap-2"><span>削除する未実績の授業</span><strong class="whitespace-nowrap">${fn:length(plan.lessons)} <span>件</span></strong></li>
          <li class="flex justify-between gap-2"><span>取り消す未開始の会場予約</span><strong class="whitespace-nowrap">${fn:length(plan.bookings)} <span>件</span></strong></li>
        </ul>
        <p>未実施の選考日時を維持し、会場を未定に戻します。予約者には自動通知されません。</p>
      </div>
    </div>
  </c:if>
  <form method="post" action="<c:url value='/app/timetable/calendar'/>" class="flex flex-wrap gap-3 border-t border-base-300 pt-4 max-sm:flex-col">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <input type="hidden" name="operation" value="confirm">
    <input type="hidden" name="scope" value="${calendarScope}">
    <input type="hidden" name="token" value="<c:out value='${reviewToken}'/>">
    <button class="btn btn-primary min-h-11" type="submit" <c:if test="${change.closes()}">aria-describedby="calendar-impact"</c:if>>この内容で確定する</button>
    <a class="btn btn-ghost min-h-11" href="<c:url value='/app/timetable/index'/>?tab=month&amp;date=${change.first}&amp;scope=${calendarScope}">変更せず月表示に戻る</a>
  </form>
</div>
