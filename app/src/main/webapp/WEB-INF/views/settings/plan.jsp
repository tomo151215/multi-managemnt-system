<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="planUrl" value="/app/settings/plan" />
<c:set var="selected" value="${plan.selected}"/>
<c:set var="fields">
  <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
  <input type="hidden" name="year" value="${plan.year}">
  <input type="hidden" name="course" value="${empty selected ? 0 : selected.id}">
</c:set>
<div class="space-y-6">
  <a class="link inline-block text-sm underline-offset-4" href="<c:url value='/app/settings/index?tab=curriculum'/>">教育課程の設定に戻る</a>
  <c:if test="${not empty planError}"><p role="alert" class="alert alert-error alert-soft"><c:out value="${planError}"/></p></c:if>
  <c:if test="${not empty planNotice}"><p role="status" class="alert alert-success alert-soft"><c:out value="${planNotice}"/></p></c:if>
  <c:if test="${empty plan.years}"><p>「学校・年度」で年度と学期を登録してください。</p></c:if>
  <c:if test="${not empty plan.years}">
    <form method="get" action="${planUrl}" class="flex flex-wrap items-end gap-3">
      <label class="grid gap-2 text-sm font-semibold">対象年度
        <select class="select w-40" name="year">
          <c:forEach var="y" items="${plan.years}"><option value="${y}" ${y==plan.year?'selected':''}>${y}年度</option></c:forEach>
        </select>
      </label>
      <button class="btn min-h-11">年度を表示</button>
    </form>
    <section class="space-y-3">
      <h2 class="text-lg font-bold">${plan.year}年度の学期</h2>
      <p class="text-sm">開始前の学期のみ訂正できます。日付変更後は、週時間割の適用期間と予測用授業週を確認してください。</p>
      <c:forEach var="t" items="${plan.terms}">
        <form method="post" action="${planUrl}" class="flex flex-wrap items-end gap-3 border-t border-base-300 pt-3 text-sm">
          ${fields}
          <input type="hidden" name="version" value="${t.version}">
          <input type="hidden" name="term" value="${t.id}">
          <strong class="self-center max-sm:basis-full">${t.number==1?'前期':'後期'}</strong>
          <c:choose>
            <c:when test="${t.start.isAfter(plan.today)}">
              <label class="grid gap-1">開始日<input type="date" class="input w-44" required name="start" value="${t.start}"></label>
              <label class="grid gap-1">終了日<input type="date" class="input w-44" required name="end" value="${t.end}"></label>
              <button class="btn min-h-11" name="operation" value="term">学期を訂正</button>
            </c:when>
            <c:otherwise><span>${t.start} 〜 ${t.end}　開始済み</span></c:otherwise>
          </c:choose>
        </form>
      </c:forEach>
    </section>
    <section class="space-y-4 border-t border-base-300 pt-5">
      <h2 class="text-lg font-bold">課程と開講科目</h2>
      <form method="get" action="${planUrl}" class="flex flex-wrap items-end gap-3">
        <input type="hidden" name="year" value="${plan.year}">
        <label class="grid min-w-0 flex-1 gap-1 text-sm max-sm:basis-full">年度課程
          <select class="select w-full" required name="course"><option value="">課程を選択</option>
            <c:forEach var="item" items="${plan.courses}">
              <option value="${item.id}" ${item.id==selected.id?'selected':''}><c:out value="${item.label}"/></option>
            </c:forEach>
          </select>
        </label>
        <button class="btn min-h-11">開講科目を表示</button>
      </form>
      <c:if test="${not empty selected}">
        <h3 class="font-semibold"><c:out value="${selected.label}"/></h3>
        <p class="text-sm leading-6">設定未完了の学期は、必修・選択・非開講から選べます。開講する学期の課程が未登録の場合は、保存時に作成します。</p>
        <c:if test="${empty plan.offerings}"><p class="text-sm">開講予定の科目はありません。</p></c:if>
        <c:forEach var="o" items="${plan.offerings}">
          <form method="post" action="${planUrl}" class="flex flex-wrap items-end gap-3 border-t border-base-300 py-3 text-sm">
            ${fields}
            <input type="hidden" name="version" value="${o.version}">
            <input type="hidden" name="subject" value="${o.subject}">
            <strong class="min-w-36 flex-1 self-center wrap-anywhere max-sm:basis-full"><c:out value="${o.name}"/></strong>
            <c:forEach var="choice" items="${[['first','前期',o.first],['second','後期',o.second]]}" varStatus="i">
              <label class="grid gap-1">${choice[1]}
                <c:choose>
                  <c:when test="${!plan.terms[i.index].start.isAfter(plan.today)}">
                    <input type="hidden" name="${choice[0]}" value="${choice[2]}">
                    <span class="flex min-h-10 w-32 items-center">${choice[2]=='REQUIRED'?'必修':choice[2]=='ELECTIVE'?'選択':choice[2]=='OFF'?'非開講':'設定未完了'}</span>
                  </c:when>
                  <c:otherwise>
                    <select class="select w-32" name="${choice[0]}" required>
                      <c:if test="${choice[2]=='MISSING'}"><option value="MISSING">設定未完了</option></c:if>
                      <option value="REQUIRED" ${choice[2]=='REQUIRED'?'selected':''}>必修</option>
                      <c:if test="${!o.hr}"><option value="ELECTIVE" ${choice[2]=='ELECTIVE'?'selected':''}>選択</option></c:if>
                      <option value="OFF" ${choice[2]=='OFF'?'selected':''}>非開講</option>
                    </select>
                  </c:otherwise>
                </c:choose>
              </label>
            </c:forEach>
            <c:if test="${plan.terms[1].start.isAfter(plan.today)}"><button class="btn min-h-11" name="operation" value="offering">開講を訂正</button></c:if>
            <c:if test="${plan.terms[0].start.isAfter(plan.today)}">
              <label class="flex min-h-10 basis-full items-center gap-2">
                <input type="checkbox" class="checkbox checkbox-sm" name="confirmed" value="yes">前後期とも非開講にするとき、年度科目から外すことを確認しました
              </label>
            </c:if>
          </form>
        </c:forEach>
        <c:if test="${empty plan.offerings and plan.terms[0].start.isAfter(plan.today)}">
          <details class="border-t border-base-300">
            <summary class="cursor-pointer py-3 text-sm font-semibold">未使用の年度課程を作り直す</summary>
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
          </details>
        </c:if>
      </c:if>
    </section>
  </c:if>
  <section class="space-y-3 border-t border-base-300 pt-5">
    <h2 class="text-lg font-bold">学校共通の時限　将来の適用分</h2>
    <c:if test="${empty plan.periods}"><p class="text-sm">適用開始前の時限はありません。</p></c:if>
    <c:forEach var="p" items="${plan.periods}">
      <form method="post" class="flex flex-wrap items-end gap-3 border-t border-base-300 py-3 text-sm" action="${planUrl}">
        ${fields}
        <input type="hidden" name="period" value="${p.id}">
        <input type="hidden" name="version" value="${p.version}">
        <input type="hidden" name="start" value="${p.start}">
        <strong class="basis-full">${p.number}番　${p.start}から</strong>
        <label class="grid gap-1">時限名<input name="name" class="input w-44" maxlength="80" required value="<c:out value='${p.name}'/>"></label>
        <label class="grid gap-1">開始時刻<input class="input w-36" name="from" value="${p.from}" required></label>
        <label class="grid gap-1">終了時刻<input class="input w-36" name="until" value="${p.until}" required></label>
        <button class="btn min-h-11" name="operation" value="period">時限を訂正</button>
      </form>
    </c:forEach>
  </section>
</div>
