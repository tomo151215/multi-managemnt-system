<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="clock.jspf" %>
<c:url var="planUrl" value="/app/settings/plan" />
<c:set var="selected" value="${plan.selected}"/>
<c:set var="fields">
  <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
  <input type="hidden" name="year" value="${plan.year}">
  <input type="hidden" name="course" value="${empty selected ? 0 : selected.id}">
</c:set>
<c:url var="settingsUrl" value="/app/settings/index" />
<div class="settings-page workspace-stack">
  <c:set var="currentTab" value="curriculum" />
  <%@ include file="tabs.jspf" %>
  <c:if test="${not empty planError}"><p role="alert" class="alert alert-error alert-soft"><c:out value="${planError}"/></p></c:if>
  <c:if test="${not empty planNotice}"><p role="status" class="alert alert-success alert-soft"><c:out value="${planNotice}"/></p></c:if>
  <p data-pending-context role="alert" class="settings-warning text-sm" hidden>選択内容はまだ反映されていません。年度や開講科目を表示してから保存してください。</p>
  <c:if test="${empty plan.years}"><p>「学校・年度」で年度と学期を登録してください。</p></c:if>
  <c:if test="${not empty plan.years}">
    <section class="workspace-panel space-y-3" id="terms">
    <form method="get" action="${planUrl}#terms" class="flex flex-wrap items-end gap-3">
      <label class="grid gap-2 text-sm font-semibold">対象年度
        <select class="select w-auto" name="year" data-setting-context="${plan.year}">
          <c:forEach var="y" items="${plan.years}"><option value="${y}" ${y==plan.year?'selected':''}>${y}年度</option></c:forEach>
        </select>
      </label>
      <button class="btn min-h-11">年度を表示</button>
    </form>
      <header class="workspace-head"><h2><span>${plan.year}年度</span>　学期</h2></header>
      <p class="text-sm">開始前の学期のみ訂正できます。日付変更後は、週時間割の適用期間と予測用授業週を確認してください。</p>
      <c:forEach var="t" items="${plan.terms}">
        <form method="post" action="${planUrl}" data-term-dates class="flex flex-wrap items-end gap-3 border-t border-base-300 py-3 text-sm tabular-nums focus-within:bg-primary/5">
          ${fields}
          <input type="hidden" name="version" value="${t.version}">
          <input type="hidden" name="term" value="${t.id}">
          <strong id="plan-term-${t.number}" class="self-center max-sm:basis-full">${t.number==1?'前期':'後期'}</strong>
          <c:choose>
            <c:when test="${t.start.isAfter(plan.today)}">
              <c:set var="yearStart" value="${t.start.withYear(plan.year).withDayOfMonth(1).withMonth(4)}" />
              <c:set var="earliest" value="${t.number == 2 ? plan.terms[0].end.plusDays(1) : yearStart}" />
              <c:set var="latest" value="${t.number == 1 ? plan.terms[1].start.minusDays(1) : yearStart.plusYears(1).minusDays(1)}" />
              <label class="grid gap-1">開始日<input type="date" class="input w-44" required name="start" min="${earliest.isAfter(plan.today) ? earliest : plan.today.plusDays(1)}" max="${latest}" value="${t.start}"></label>
              <label class="grid gap-1">終了日<input type="date" class="input w-44" required name="end" min="${t.start}" max="${latest}" value="${t.end}"></label>
              <button class="btn min-h-11 max-sm:w-full" name="operation" value="term" aria-describedby="plan-term-${t.number}">学期を訂正</button>
            </c:when>
            <c:otherwise><span>${t.start} 〜 ${t.end}</span><span class="quiet">開始済み</span></c:otherwise>
          </c:choose>
        </form>
      </c:forEach>
    </section>
    <section class="workspace-panel space-y-4" id="courses">
      <h2 class="text-lg font-bold">課程と開講科目</h2>
      <c:choose>
      <c:when test="${empty plan.courses}"><a class="link text-sm" href="${settingsUrl}?tab=curriculum">年度課程を登録してください。</a></c:when>
      <c:otherwise>
      <form method="get" action="${planUrl}#courses" class="flex flex-wrap items-end gap-3">
        <input type="hidden" name="year" value="${plan.year}">
        <label class="grid min-w-0 flex-1 gap-1 text-sm max-sm:basis-full">年度課程
          <select class="select w-full" required name="course" data-setting-context="${selected.id}"><option value="">課程を選択</option>
            <c:forEach var="item" items="${plan.courses}">
              <option value="${item.id}" ${item.id==selected.id?'selected':''}><c:out value="${item.label}"/></option>
            </c:forEach>
          </select>
        </label>
        <button class="btn min-h-11">開講科目を表示</button>
      </form>
      </c:otherwise>
      </c:choose>
      <c:if test="${not empty selected}">
        <h3 id="plan-course" class="flex flex-wrap gap-x-3 gap-y-1 border-s-4 border-primary ps-3 font-semibold wrap-anywhere"><span>${plan.year}年度</span><span data-no-translate><c:out value="${selected.label}"/></span></h3>
        <p class="text-sm leading-6">設定未完了の学期は、必修・選択・非開講から選べます。開講する学期の課程が未登録の場合は、保存時に作成します。</p>
        <c:if test="${empty plan.offerings}"><p class="text-sm">開講予定の科目はありません。</p></c:if>
        <c:forEach var="o" items="${plan.offerings}" varStatus="row">
          <form method="post" data-offering action="${planUrl}" class="grid grid-cols-2 items-end gap-3 border-t border-base-300 py-3 text-sm focus-within:bg-primary/5 motion-safe:transition-colors motion-safe:duration-150 md:flex md:flex-wrap">
            ${fields}
            <input type="hidden" name="version" value="${o.version}">
            <input type="hidden" name="subject" value="${o.subject}">
            <strong id="plan-subject-${row.index}" class="col-span-full self-center wrap-anywhere md:min-w-36 md:flex-1"><c:out value="${o.name}"/></strong>
            <c:forEach var="choice" items="${[['first','前期',o.first],['second','後期',o.second]]}" varStatus="i">
              <label class="grid min-w-0 gap-1 font-medium md:w-36">${choice[1]}
                <c:choose>
                  <c:when test="${!plan.terms[i.index].start.isAfter(plan.today)}">
                    <input type="hidden" name="${choice[0]}" value="${choice[2]}">
                    <span class="flex min-h-11 items-center rounded-field bg-base-200 px-3">${choice[2]=='REQUIRED'?'必修':choice[2]=='ELECTIVE'?'選択':choice[2]=='OFF'?'非開講':'設定未完了'}</span>
                  </c:when>
                  <c:otherwise>
                    <select class="select min-h-11 w-full has-[option:checked:not([selected]):not([value=MISSING])]:border-primary" name="${choice[0]}" required aria-describedby="plan-subject-${row.index}">
                      <c:if test="${choice[2]=='MISSING'}"><option value="MISSING">設定未完了</option></c:if>
                      <option value="REQUIRED" ${choice[2]=='REQUIRED'?'selected':''}>必修</option>
                      <c:if test="${!o.hr}"><option value="ELECTIVE" ${choice[2]=='ELECTIVE'?'selected':''}>選択</option></c:if>
                      <option value="OFF" ${choice[2]=='OFF'?'selected':''}>非開講</option>
                    </select>
                  </c:otherwise>
                </c:choose>
              </label>
            </c:forEach>
            <c:if test="${plan.terms[1].start.isAfter(plan.today)}"><button class="btn col-span-full min-h-11" name="operation" value="offering" aria-describedby="plan-subject-${row.index} plan-course">開講を訂正</button></c:if>
            <c:if test="${plan.terms[1].start.isAfter(plan.today)}">
              <label class="col-span-full flex min-h-11 basis-full cursor-pointer items-center gap-3 rounded-field bg-warning/15 p-3 leading-6">
                <input type="checkbox" class="checkbox checkbox-sm" name="confirmed" value="yes">前後期とも非開講にするとき、年度科目から外すことを確認しました
              </label>
            </c:if>
          </form>
        </c:forEach>
        <c:if test="${empty plan.offerings and plan.terms[0].start.isAfter(plan.today)}">
          <section class="border-t border-base-300">
            <h3 class="py-3 text-sm font-semibold">未使用の年度課程を作り直す</h3>
            <form method="post" action="${planUrl}" class="flex flex-wrap items-end gap-3 text-sm">
              ${fields}
              <input type="hidden" name="version" value="${selected.version}">
              <c:forEach var="choice" items="${[['target','コース',plan.choices,selected.courseId],['classroom','年度クラス',plan.classes,selected.classId]]}">
                <label class="grid w-full max-w-80 gap-1">${choice[1]}
                  <select class="select w-full" required name="${choice[0]}">
                    <c:forEach var="opt" items="${choice[2]}">
                      <option value="${opt.id}" ${opt.id==choice[3]?'selected':''}><c:out value="${opt.name}"/></option>
                    </c:forEach>
                  </select>
                </label>
              </c:forEach>
              <label class="grid gap-1">学年<input type="number" class="input w-28" name="grade" min="1" max="65535" value="${selected.grade}" required></label>
              <label class="flex min-h-11 basis-full items-center gap-2"><input type="checkbox" name="confirmed" value="yes" required class="checkbox checkbox-sm">選択した年度課程と前後期の課程を新しく登録し直します</label>
              <button class="btn min-h-11" name="operation" value="rebuild">この課程を作り直す</button>
            </form>
          </section>
        </c:if>
      </c:if>
    </section>
  </c:if>
  <section class="workspace-panel space-y-3" id="periods">
    <h2 class="text-lg font-bold">学校共通の時限　将来の適用分</h2>
    <c:if test="${not empty plan.periods}"><p id="period-impact" class="border-s-4 border-warning bg-warning/10 p-3 text-sm leading-6">訂正すると、次の版の前日まで全コースの未確定授業と名簿を作り直します。出欠がある場合や時間が重複する場合は保存できません。</p></c:if>
    <c:if test="${empty plan.periods}"><p class="text-sm">適用開始前の時限はありません。</p></c:if>
    <c:forEach var="p" items="${plan.periods}">
      <form method="post" data-settings-times class="flex flex-wrap items-end gap-3 border-t border-base-300 py-3 text-sm" action="${planUrl}">
        ${fields}
        <input type="hidden" name="period" value="${p.id}">
        <input type="hidden" name="version" value="${p.version}">
        <input type="hidden" name="start" value="${p.start}">
        <strong id="plan-period-${p.id}" class="basis-full tabular-nums"><span>時限番号</span> ${p.number}　<span>適用開始日</span> ${p.start}</strong>
        <label class="grid gap-1">時限名<input name="name" class="input w-44" maxlength="80" required value="<c:out value='${p.name}'/>"></label>
        <label class="grid gap-1">開始時刻<input class="input w-36" name="from" type="time" step="1" value="${p.from}" required></label>
        <label class="grid gap-1">終了時刻<span class="settings-end">
            <input class="input w-40" name="until" type="time" step="1" ${p.until=='24:00:00' || p.until=='24:00' ? 'disabled' : 'required'} value="${p.until=='24:00:00' || p.until=='24:00' ? '' : p.until}">
            <button type="button" class="btn" data-end-time aria-pressed="${p.until=='24:00:00' || p.until=='24:00'}" dir="ltr">24:00</button>
            <input type="hidden" name="until" value="24:00" ${p.until=='24:00:00' || p.until=='24:00' ? '' : 'disabled'}>
        </span></label>
        <button class="btn min-h-11 max-sm:w-full" name="operation" value="period" aria-describedby="plan-period-${p.id} period-impact">時限を訂正</button>
      </form>
    </c:forEach>
  </section>
</div>
