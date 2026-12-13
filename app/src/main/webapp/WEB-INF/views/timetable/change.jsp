<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="changesUrl" value="/app/timetable/change"/>
<c:url var="dailyUrl" value="/app/timetable/index"/>
<c:set var="displayNames" value="${{'NORMAL':'通常','EXAM':'試験','EVENT':'行事','CANCEL':'取消済み'}}"/>
<div class="space-y-5" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none"
     hx-push-url="true" hx-sync="#dashboard-menu:replace">
  <nav aria-label="対象日の時間割">
    <a class="link text-sm underline-offset-4" href="${dailyUrl}?tab=day&amp;scope=all&amp;date=${plan.date}">当日の全コースを表示</a>
  </nav>
  <c:if test="${not empty changeError}"><p role="alert" class="alert alert-error alert-soft"><c:out value="${changeError}"/></p></c:if>
  <c:if test="${not empty changeNotice}"><p role="status" class="alert alert-success alert-soft"><c:out value="${changeNotice}"/></p></c:if>
  <div class="flex flex-wrap items-end gap-4 border-b border-base-300 pb-5">
    <form action="${changesUrl}" method="get" class="flex flex-wrap items-end gap-2">
      <label class="text-sm font-semibold">対象日
        <input class="input mt-1 block w-44" type="date" name="date" value="${plan.date}" min="1000-04-01" max="9999-03-31" required>
      </label>
      <button class="btn" type="submit">日付変更</button>
    </form>
    <c:if test="${not empty plan.courses}">
      <form action="${changesUrl}" method="get" class="flex min-w-0 flex-1 flex-wrap items-end gap-2 max-sm:basis-full">
        <input type="hidden" name="date" value="${plan.date}">
        <label class="min-w-0 flex-1 text-sm font-semibold">学期・課程
          <select class="select mt-1 block w-full" name="curriculum" required>
            <option value="">対象の課程を選択</option>
            <c:forEach var="course" items="${plan.courses}">
              <option value="${course.id}" ${plan.curriculum == course.id ? 'selected' : ''}><c:out value="${course.label}"/>${course.ready ? '' : '（設定未完了）'}</option>
              <c:if test="${plan.curriculum == course.id}"><c:set var="selectedCourse" value="${course}"/></c:if>
            </c:forEach>
          </select>
        </label>
        <button class="btn" type="submit">表示</button>
      </form>
    </c:if>
  </div>
  <c:choose>
    <c:when test="${plan.dayKind != 'OPEN'}"><p>開校日のみ変更できます。<a class="link" href="${dailyUrl}?tab=month&amp;date=${plan.date}">年間日程を確認</a></p></c:when>
    <c:when test="${empty plan.courses}"><p>この日の学期課程が未設定です。</p></c:when>
    <c:when test="${plan.curriculum == 0}"><p class="text-sm text-base-content/80">学期・課程を選択すると、その日の配置ごとに授業を変更できます。</p></c:when>
    <c:when test="${empty plan.placements or empty plan.slots}"><p>時限または週時間割の配置が未設定です。</p></c:when>
    <c:otherwise>
      <h2 class="break-all text-lg font-bold">${plan.date}　<c:out value="${selectedCourse.label}"/></h2>
      <c:if test="${not selectedCourse.ready}"><p class="alert">履修または週時間割の設定が未完了です。</p></c:if>
      <p class="text-sm leading-6 text-base-content/80">対象日の授業だけを変更します。振替・追加には同じ学期課程の週時間割から配置を選びます。試験・行事に変更する場合も、採用した配置の教員・教室・履修者が引き継がれます。</p>
      <div class="divide-y divide-base-300">
        <c:forEach var="slot" items="${plan.slots}" varStatus="index">
          <c:set var="blank" value="${slot.original == 0 and slot.changeId == 0}"/>
          <section class="space-y-3 py-4">
            <h3 class="flex flex-wrap items-center gap-3 font-bold tabular-nums">
              <c:out value="${slot.label}"/>
              <span class="text-sm">${blank ? '空欄' : displayNames[slot.display]}</span>
              <c:if test="${slot.event != 0}"><c:forEach var="event" items="${plan.events}">
                <c:if test="${event.id == slot.event}"><span class="break-all"><c:out value="${event.name}"/></span></c:if>
              </c:forEach></c:if>
            </h3>
            <c:forEach var="p" items="${plan.placements}">
              <c:if test="${slot.content == p.id or (slot.content == 0 and slot.original == p.id)}">
                <p class="break-all text-sm text-base-content/80"><c:out value="${p.label}"/></p>
              </c:if>
            </c:forEach>
            <c:choose>
              <c:when test="${slot.locked}"><p class="text-sm font-semibold">出欠記録があるため変更できません。</p></c:when>
              <c:otherwise>
                <details class="collapse collapse-arrow bg-base-200">
                  <summary class="collapse-title font-semibold">${blank ? '授業を追加' : 'この配置を変更'}</summary>
                  <form method="post" action="${changesUrl}" hx-boost="false" class="collapse-content space-y-4">
                    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
                    <input type="hidden" name="date" value="${plan.date}">
                    <input type="hidden" name="curriculum" value="${plan.curriculum}">
                    <input type="hidden" name="revision" value="${revision}">
                    <input type="hidden" name="slot" value="${index.index}">
                    <div class="grid gap-3 sm:grid-cols-[10rem_1fr]">
                      <label class="min-w-0 text-sm font-semibold">授業区分
                        <select class="select mt-1 block w-full" name="display">
                          <c:forEach var="code" items="${['NORMAL','EXAM','EVENT']}">
                            <option value="${code}" ${slot.display == code ? 'selected' : ''}>${displayNames[code]}</option>
                          </c:forEach>
                        </select>
                      </label>
                      <label class="min-w-0 text-sm font-semibold">採用する週時間割の配置
                        <select class="select mt-1 block w-full" name="content">
                          <option value="0">配置を選択</option>
                          <c:forEach var="p" items="${plan.placements}">
                            <option value="${p.id}" ${slot.content == p.id ? 'selected' : ''}><c:out value="${p.label}"/></option>
                          </c:forEach>
                        </select>
                      </label>
                    </div>
                    <div class="grid gap-3 sm:grid-cols-2">
                      <label class="min-w-0 text-sm font-semibold">同日の行事に参加
                        <select class="select mt-1 block w-full" name="event">
                          <option value="0">指定なし</option>
                          <c:forEach var="event" items="${plan.events}">
                            <option value="${event.id}" ${slot.event == event.id ? 'selected' : ''}><c:out value="${event.name}"/></option>
                          </c:forEach>
                        </select>
                      </label>
                      <label class="min-w-0 text-sm font-semibold">または新しい行事名
                        <input class="input mt-1 block w-full" type="text" name="eventName" maxlength="180">
                      </label>
                    </div>
                    <div class="flex flex-wrap gap-2">
                      <button type="submit" class="btn" name="action" value="SAVE">${blank ? '追加する' : '変更を保存'}</button>
                      <c:if test="${slot.changeId != 0}">
                        <button type="submit" class="btn btn-outline" name="action" value="RESTORE">${slot.original == 0 ? '追加を取り消す' : '週時間割に戻す'}</button>
                      </c:if>
                      <c:if test="${slot.original != 0 and slot.content != 0}">
                        <button type="submit" class="btn btn-outline btn-error" name="action" value="CANCEL">この授業を取り消す</button>
                      </c:if>
                    </div>
                  </form>
                </details>
              </c:otherwise>
            </c:choose>
          </section>
        </c:forEach>
      </div>
    </c:otherwise>
  </c:choose>
</div>
