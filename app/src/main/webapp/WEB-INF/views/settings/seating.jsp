<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="url" value="/app/settings/seating" />
<c:url var="settingsUrl" value="/app/settings/index" />
<c:set var="currentTab" value="classroom" />
<div class="settings-page workspace-stack">
<%@ include file="tabs.jspf" %>
<c:set var="p" value="${seating}" />
<c:set var="yearEnd">${p.year + 1}-03-31</c:set>
<c:if test="${not empty seatingError}">
    <p class="alert alert-error alert-soft" role="alert" tabindex="-1" autofocus><c:out value="${seatingError}" /></p>
</c:if>
<c:if test="${not empty seatingNotice}">
    <p class="alert alert-success alert-soft" role="status"><c:out value="${seatingNotice}" /></p>
</c:if>
<div class="workspace-panel">
    <p data-pending-context role="alert" class="settings-warning mb-3 text-sm" hidden>選択内容はまだ反映されていません。年度、座席表、表示日を切り替えてから保存してください。</p>
<c:if test="${not empty p.years}">
<div class="flex flex-wrap items-end gap-4 border-b border-base-300 pb-5">
    <form method="get" action="${url}" class="flex min-w-0 flex-wrap items-end gap-2">
        <input type="hidden" name="tab" value="classroom">
        <label class="text-sm font-semibold">対象年度
            <select class="select mt-2 block w-auto text-base font-normal" name="year" data-setting-context="${p.year}" required>
                <c:forEach var="year" items="${p.years}">
                    <option value="${year}" ${year == p.year ? 'selected' : ''}>${year}年度</option>
                </c:forEach>
            </select>
        </label>
        <button class="btn min-h-11">切替</button>
    </form>
    <form method="get" action="${url}" class="flex min-w-0 flex-1 basis-72 items-end gap-2">
        <input type="hidden" name="tab" value="classroom">
        <input type="hidden" name="year" value="${p.year}">
        <label class="min-w-0 flex-1 text-sm font-semibold">座席表
            <select class="select mt-2 w-full text-base font-normal" name="plan" data-setting-context="${p.plan.id}">
                <option value="">新しい座席表を作成</option>
                <c:forEach var="opt" items="${p.plans}">
                    <option data-no-translate value="${opt.id}" ${opt.id == p.plan.id ? 'selected' : ''}><c:out value="${opt.label}" /></option>
                </c:forEach>
            </select>
        </label>
        <button class="btn min-h-11">開く</button>
    </form>
</div>
</c:if>
<c:if test="${not empty p.plan}">
    <header class="workspace-head mt-4"><h2 id="seating-target" class="wrap-anywhere border-s-4 border-primary ps-3"><span>${p.year}年度</span>　<span data-no-translate><c:out value="${p.plan.label}" /></span></h2></header>
    <form action="${url}" method="get" class="my-4 flex flex-wrap items-end gap-2">
        <input type="hidden" name="tab" value="classroom">
        <input type="hidden" name="plan" value="${p.plan.id}">
        <input type="hidden" name="year" value="${p.year}">
        <label class="text-sm font-semibold">表示日・席替え開始日
            <input class="input mt-2 block text-base font-normal" type="date" name="date" data-setting-context="${p.date}" value="${p.date}" min="${p.plan.start}" max="${p.plan.end}" required>
        </label>
        <button class="btn min-h-11">この日を表示</button>
    </form>
    <p class="quiet mb-2">各版の開始日と配置（行 × 列）</p>
    <nav class="mb-5 flex flex-wrap gap-2" aria-label="各版の開始日">
        <c:forEach var="layout" items="${p.layouts}">
            <a class="btn min-h-11 tabular-nums aria-[current=true]:ring-2 aria-[current=true]:ring-primary ${layout.id == p.layout.id ? 'btn-active' : ''}" aria-current="${layout.id == p.layout.id ? 'true' : 'false'}"
               href="${url}?tab=classroom&amp;year=${p.year}&amp;plan=${p.plan.id}&amp;date=${layout.start}">
                <span>${layout.start}〜</span> <span>${layout.rows} × ${layout.cols}</span>
            </a>
        </c:forEach>
    </nav>
    <c:choose>
        <c:when test="${empty p.layout}"><p class="my-4 text-sm">この日に有効な座席表版はありません。</p></c:when>
        <c:otherwise>
            <c:set var="editable" value="${not p.date.isBefore(p.tomorrow) and not empty p.until}" />
            <form method="post" action="${url}" class="space-y-4" data-seats>
                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}' />">
                <input type="hidden" name="planToken" value="<c:out value='${requestScope.planToken}' />">
                <input type="hidden" name="operation" value="assign">
                <input type="hidden" name="year" value="${p.year}">
                <input type="hidden" name="plan" value="${p.plan.id}">
                <input type="hidden" name="version" value="${p.plan.version}">
                <input type="hidden" name="layout" value="${p.layout.id}">
                <input type="hidden" name="start" value="${p.date}">
                <h3 id="seating-date" class="flex flex-wrap items-center gap-3 font-bold tabular-nums"><span>座席</span> ${p.date} <span class="rounded-field px-2 py-1 text-sm ${editable ? 'bg-primary/10 text-primary' : 'bg-base-200'}">${editable ? '席替え可' : '参照のみ'}</span></h3>
                <p class="text-sm leading-6 text-base-content/80">
                    ${editable ? '生徒を選択して席替えできます。空席に変更しても生徒は出欠の対象に残ります。' : 'この日は閲覧のみです。席替えには、学期内の明日以降の日付を選んでください。'}
                </p>
                <div class="settings-seat-map overflow-auto" tabindex="0" role="region" aria-label="座席の配置" aria-describedby="seating-target seating-date">
                    <table class="table table-sm table-pin-rows table-pin-cols whitespace-nowrap text-center tabular-nums">
                        <thead><tr><th scope="col">行／列</th>
                            <c:forEach begin="1" end="${p.layout.cols}" var="col"><th scope="col">${col}列</th></c:forEach>
                        </tr></thead>
                        <tbody>
                            <c:forEach var="seat" items="${p.seats}">
                                <c:if test="${seat.col == 1}"><tr class="focus-within:bg-primary/5 hover:bg-base-200/50"><th scope="row">${seat.row}行</th></c:if>
                                <c:choose>
                                    <c:when test="${not seat.usable}"><td class="bg-base-200 text-base-content/80">利用しない</td></c:when>
                                    <c:when test="${not editable}"><td><c:choose><c:when test="${empty seat.student}">空席</c:when><c:otherwise><span data-no-translate><c:out value="${seat.name}" /></span></c:otherwise></c:choose></td></c:when>
                                    <c:otherwise>
                                        <td class="focus-within:bg-primary/10">
                                            <select class="select min-h-11 min-w-44 text-base aria-invalid:ring-2 aria-invalid:ring-error motion-safe:transition-shadow motion-safe:duration-150 ${empty seat.student ? 'has-[option:checked:not(:first-child)]:border-primary' : 'has-[option[selected]:not(:checked)]:border-primary'}" name="seat-${seat.row}-${seat.col}" aria-label="${seat.row}行${seat.col}列" aria-errormessage="seating-duplicate">
                                                <option value="">空席</option>
                                                <c:if test="${not empty seat.student}">
                                                    <option data-no-translate value="${seat.student}" selected><c:out value="${seat.name}" /></option>
                                                </c:if>
                                                <c:forEach var="candidate" items="${p.students}">
                                                    <c:if test="${candidate.id != seat.student}">
                                                        <option data-no-translate value="${candidate.id}"><c:out value="${candidate.label}" /></option>
                                                    </c:if>
                                                </c:forEach>
                                            </select>
                                        </td>
                                    </c:otherwise>
                                </c:choose>
                                <c:if test="${seat.col == p.layout.cols}"></tr></c:if>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
                <c:if test="${editable}">
                    <p id="seating-duplicate" class="settings-warning text-sm font-semibold" role="alert" hidden data-seat-duplicate>同じ生徒が複数の席にいます。重複している席を変更してください。</p>
                    <div class="flex flex-wrap items-end gap-3">
                        <p class="text-sm"><span>席替え開始日</span><strong class="mt-2 flex min-h-11 items-center">${p.date}</strong></p>
                        <label class="text-sm font-semibold">席替え終了日（当日を含む）
                            <input type="date" class="input mt-2 block text-base font-normal" name="end" min="${p.date}" max="${p.until}" value="${p.until}" required>
                        </label>
                        <button class="btn btn-primary min-h-11 max-sm:w-full" aria-describedby="seating-target seating-date seating-duration">割当を保存する</button>
                    </div>
                    <p id="seating-duration" class="border-s-4 border-primary bg-primary/5 p-3 text-sm leading-6">変更は指定期間だけ有効です。終了日の翌日から元の割当に戻ります。学期や座席表版をまたぐ場合は期間を分けてください。</p>
                </c:if>
            </form>
            <details class="mt-6">
                <summary class="min-h-11 cursor-pointer py-3 font-semibold">この版の割当履歴（${p.history.size()}件）</summary>
                <div class="overflow-x-auto" tabindex="0" role="region" aria-label="この版の割当履歴">
                    <table class="table table-sm whitespace-nowrap">
                        <thead><tr><th scope="col">座席</th><th scope="col">生徒</th><th scope="col">開始日</th><th scope="col">終了日</th></tr></thead>
                        <tbody>
                            <c:forEach var="item" items="${p.history}">
                                <tr><td>${item.row}行${item.col}列</td><td><c:out value="${item.name}" /></td>
                                    <td>${item.start}</td><td><c:out value="${item.end}" default="指定なし" /></td></tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </details>
        </c:otherwise>
    </c:choose>
</c:if>
<section class="mt-5 space-y-4 ${not empty p.plan ? 'border-t border-base-300 pt-5' : ''}">
    <header class="workspace-head"><h2><span>${p.year}年度</span>　<span>${empty p.plan ? '新しい座席表を作成' : '新しいレイアウト版を登録'}</span></h2></header>
    <c:if test="${not empty p.plan}"><p data-no-translate class="font-semibold wrap-anywhere"><c:out value="${p.plan.label}" /></p></c:if>
    <c:choose>
        <c:when test="${empty p.years or empty p.scopes or empty p.rooms}">
            <p class="text-sm">年度クラスと授業用の教室を先に登録してください。</p>
            <div class="flex flex-wrap gap-2">
                <a class="btn" href="${settingsUrl}?tab=curriculum">教育課程・評価</a>
                <a class="btn" href="${settingsUrl}?tab=classroom">教室・座席</a>
            </div>
        </c:when>
        <c:when test="${p.year lt p.tomorrow.minusMonths(3).getYear() or (not empty p.plan and p.plan.end.isBefore(p.tomorrow))}">
            <p class="text-sm">対象期間が終了したため、既存の座席表を閲覧できます。</p>
        </c:when>
        <c:otherwise>
            <p class="text-sm leading-6 text-base-content/80">レイアウトの変更は新しい版で管理します。登録済みの座席や割当は上書きしません。利用しない位置を含めて400マスまでです。</p>
            <form method="post" action="${url}" class="max-w-2xl space-y-4" data-seat-layout>
                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}' />">
                <input type="hidden" name="planToken" value="<c:out value='${requestScope.planToken}' />">
                <input type="hidden" name="operation" value="layout">
                <input type="hidden" name="year" value="${p.year}">
                <input type="hidden" name="plan" value="${empty p.plan ? 0 : p.plan.id}">
                <input type="hidden" name="version" value="${empty p.plan ? 0 : p.plan.version}">
                <c:if test="${empty p.plan}">
                    <label class="block text-sm font-semibold">座席表名
                        <input class="input mt-2 block w-full text-base font-normal" name="name" required maxlength="150">
                    </label>
                    <label class="block text-sm font-semibold">授業用の教室
                        <select class="select mt-2 w-full text-base font-normal" name="room" required>
                            <option value="">選択してください</option>
                            <c:forEach var="opt" items="${p.rooms}"><option value="${opt.id}"><c:out value="${opt.label}" /></option></c:forEach>
                        </select>
                    </label>
                    <label class="block text-sm font-semibold">クラス共通・コース別・選択授業用
                        <select class="select mt-2 w-full text-base font-normal" name="scope" required>
                            <option value="">対象を選択してください</option>
                            <c:forEach var="opt" items="${p.scopes}"><option data-no-translate value="${opt.key}" data-start="${opt.start}" data-end="${opt.end}" ${opt.end.isBefore(p.tomorrow) ? 'disabled' : ''}><c:out value="${opt.label}" /></option></c:forEach>
                        </select>
                    </label>
                </c:if>
                <div class="grid grid-cols-2 gap-3 sm:grid-cols-[1fr_7rem_7rem]">
                    <label class="col-span-2 text-sm font-semibold sm:col-span-1">適用開始日
                        <input class="input mt-2 w-full text-base font-normal" name="start" type="date" data-tomorrow="${p.tomorrow}" min="${not empty p.plan and p.plan.start.isAfter(p.tomorrow) ? p.plan.start : p.tomorrow}" max="${empty p.plan ? yearEnd : p.plan.end}" required>
                    </label>
                    <label class="text-sm font-semibold">行数<input class="input mt-2 w-full text-base font-normal" name="rows" type="number" min="1" max="400" required></label>
                    <label class="text-sm font-semibold">列数<input class="input mt-2 w-full text-base font-normal" name="cols" type="number" min="1" max="400" required></label>
                </div>
                <label class="block text-sm font-semibold">利用しない位置（任意）
                    <textarea name="disabled" rows="2" class="textarea mt-2 block w-full text-base font-normal" aria-describedby="position-hint"></textarea>
                </label>
                <p id="position-hint" class="text-sm leading-6 text-base-content/80">「行-列」を空白で区切ります。例として1行2列と2行3列を使わない場合は「1-2 2-3」と入力します。</p>
                <p role="status" data-no-translate data-seat-preview class="text-sm font-semibold" hidden></p>
                <button class="btn min-h-11 max-sm:w-full ${editable ? '' : 'btn-primary'}">${empty p.plan ? '座席表を作成する' : '新しい版を登録する'}</button>
            </form>
        </c:otherwise>
    </c:choose>
</section>
</div>
</div>
