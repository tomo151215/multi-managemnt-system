<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="weeklyUrl" value="/app/timetable/weekly" />
<c:set var="term" value="${weekly.term}" />
<c:set var="version" value="${weekly.selected}" />
<c:set var="formFields">
    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
    <input type="hidden" name="term" value="${term.id}">
    <input type="hidden" name="version" value="${term.version}">
</c:set>
<div class="space-y-5">
    <a class="link inline-block text-sm underline-offset-4" href="<c:url value='/app/settings/index?tab=timetable' />">時限の設定に戻る</a>
    <c:if test="${not empty weeklyError}"><p role="alert" class="alert alert-error alert-soft"><c:out value="${weeklyError}"/></p></c:if>
    <c:if test="${not empty weeklyNotice}"><p role="status" class="alert alert-success alert-soft"><c:out value="${weeklyNotice}"/></p></c:if>
    <c:choose>
    <c:when test="${not empty review}">
        <section class="space-y-4 border-t border-base-300 pt-4">
            <h2 class="text-lg font-bold">週時間割の変更内容を確認</h2>
            <p><c:out value="${term.name}"/>　${review.start} 〜 ${review.end}</p>
            <p class="break-words text-sm leading-6"><c:out value="${review.description}"/></p>
            <table class="table tabular-nums">
                <caption class="text-left font-semibold">変更する授業と名簿</caption>
                <thead class="text-base-content"><tr><th scope="col">対象</th><th scope="col">授業</th><th scope="col">名簿（延べ）</th></tr></thead>
                <tbody>
                    <tr><th scope="row">現在</th><td>${review.oldLessons} 件</td><td>${review.oldPeople} 人</td></tr>
                    <tr><th scope="row">変更後</th><td>${review.newLessons} 件</td><td>${review.newPeople} 人</td></tr>
                </tbody>
            </table>
            <p class="text-sm leading-6">対象の未確定授業と名簿を取り除き、変更後の配置と履修に合わせて開校日分を作成します。出欠記録のある授業は変更できません。</p>
            <form action="${weeklyUrl}" method="post" class="flex flex-wrap items-center gap-3">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <input type="hidden" name="term" value="${term.id}">
                <input type="hidden" name="template" value="${version.id}">
                <input type="hidden" name="revision" value="${review.revision}">
                <button class="btn btn-primary min-h-11" name="operation" value="confirm">変更を確定する</button>
                <a class="btn min-h-11" href="${weeklyUrl}?term=${term.id}&amp;template=${version.id}">保存せず戻る</a>
            </form>
        </section>
    </c:when>
    <c:otherwise>
    <form action="${weeklyUrl}" method="get" class="flex flex-wrap items-end gap-3">
        <label class="grid min-w-0 flex-1 gap-2 text-sm font-semibold max-sm:basis-full">年度・学期・課程
            <select class="select h-11 w-full" name="term" required>
                <option value="">学期課程を選択</option>
                <c:forEach var="t" items="${weekly.terms}">
                    <option value="${t.id}" ${term.id==t.id?'selected':''}><c:out value="${t.name}" /></option>
                </c:forEach>
            </select>
        </label>
        <button class="btn btn-primary min-h-11">時間割を表示</button>
    </form>
    <c:if test="${empty weekly.terms}"><p>先に「教育課程・評価」の設定で年度と課程を登録してください。</p></c:if>
    <c:if test="${not empty term}">
        <section class="border-y border-base-300 py-4">
            <h2 class="text-lg font-bold">学期内の適用期間</h2>
            <p class="my-2 text-sm">${term.start} 〜 ${term.end}　${term.ready?'時間割設定済み':'時間割の設定未完了'}</p>
            <nav aria-label="週時間割の適用期間" class="flex flex-wrap gap-2">
                <c:forEach var="w" items="${weekly.templates}">
                    <a class="btn min-h-11 ${w.id==version.id?'btn-primary':'btn-outline'}" href="${weeklyUrl}?term=${term.id}&amp;template=${w.id}"
                       aria-current="${w.id==version.id?'page':'false'}">${w.start} 〜 ${w.end}</a>
                </c:forEach>
            </nav>
            <c:if test="${!term.end.isBefore(weekly.tomorrow)}">
                <details class="mt-2" ${empty weekly.templates?'open':''}>
                    <summary class="cursor-pointer py-3 text-sm font-semibold text-primary">未設定の期間に週時間割を作成</summary>
                    <form action="${weeklyUrl}" method="post" class="flex flex-wrap items-end gap-3 text-sm">
                        ${formFields}
                        <c:set var="earliest" value="${term.start.isBefore(weekly.tomorrow)?weekly.tomorrow:term.start}" />
                        <label class="grid gap-2">適用開始日<input class="input w-44" type="date" name="start" min="${earliest}" max="${term.end}" value="${earliest}" required></label>
                        <label class="grid gap-2">適用終了日<input class="input w-44" type="date" name="end" min="${earliest}" max="${term.end}" value="${term.end}" required></label>
                        <button class="btn min-h-11" name="operation" value="new">新しい期間を登録</button>
                    </form>
                </details>
            </c:if>
        </section>
        <c:if test="${not empty version}">
            <section class="space-y-3">
                <h2 class="text-lg font-bold">${version.start} 〜 ${version.end} の授業</h2>
                <c:if test="${version.end.isAfter(version.start) and !version.end.isBefore(weekly.tomorrow)}">
                    <details>
                        <summary class="cursor-pointer py-2 text-sm font-semibold text-primary">現在の配置を引き継いで将来の版を作成</summary>
                        <p class="my-2 text-sm leading-6">指定日の前日で元の版を終了します。変更日以降の配置と完全な週の予測設定を新しい版へ引き継ぎます。</p>
                        <form action="${weeklyUrl}" method="post" class="flex flex-wrap items-end gap-3 text-sm">
                            ${formFields}
                            <input type="hidden" name="template" value="${version.id}">
                            <input type="hidden" name="end" value="${version.end}">
                            <label class="grid gap-2">変更日<input type="date" class="input w-44" name="start" required
                                min="${version.start.isBefore(weekly.tomorrow)?weekly.tomorrow:version.start.plusDays(1)}" max="${version.end}"></label>
                            <button class="btn min-h-11" name="operation" value="split">版を分ける範囲を確認</button>
                        </form>
                    </details>
                </c:if>
                <c:set var="editable" value="${!version.start.isBefore(weekly.tomorrow)}" />
                <c:choose>
                    <c:when test="${empty weekly.slots}"><p class="text-sm">授業はまだ配置されていません。</p></c:when>
                    <c:otherwise>
                        <div class="overflow-auto rounded-field border border-base-300" role="region" aria-label="授業の配置" tabindex="0">
                            <table class="table whitespace-nowrap">
                                <thead class="text-base-content"><tr><th>曜日</th><th>時限</th><th>科目</th><th>教員</th><th>教室</th><th>座席表</th><c:if test="${editable}"><th>操作</th></c:if></tr></thead>
                                <tbody>
                                    <c:forEach var="slot" items="${weekly.slots}">
                                        <tr><th scope="row">${slot.day}</th>
                                            <c:forEach var="field" items="${[slot.period,slot.subject,slot.teacher,slot.room,slot.layout]}">
                                                <td><c:out value="${field}" default="未設定" /></td>
                                            </c:forEach>
                                            <c:if test="${editable}">
                                                <td>
                                                    <form action="${weeklyUrl}" method="post" class="flex items-center gap-2">
                                                        ${formFields}
                                                        <a class="btn btn-sm min-h-10" href="${weeklyUrl}?term=${term.id}&amp;template=${version.id}&amp;placement=${slot.id}#weekly-placement">編集</a>
                                                        <input type="hidden" name="template" value="${version.id}">
                                                        <input type="hidden" name="remove" value="${slot.id}">
                                                        <button name="operation" value="remove" class="btn btn-ghost min-h-10 text-error">配置を外す</button>
                                                    </form>
                                                </td>
                                            </c:if>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
                <c:choose>
                    <c:when test="${editable}">
                        <form id="weekly-placement" action="${weeklyUrl}" method="post" class="grid gap-4 rounded-field bg-base-200 p-4 text-sm sm:grid-cols-2 xl:grid-cols-3">
                            <h3 class="col-span-full font-bold">${empty editing ? '配置を追加' : '配置を編集'}</h3>
                            ${formFields}
                            <input type="hidden" name="template" value="${version.id}">
                            <c:if test="${not empty editing}"><input type="hidden" name="remove" value="${editing.id}"></c:if>
                            <label class="grid gap-2">曜日
                                <select name="day" class="select w-full" required>
                                    <c:forEach var="d" items="${['月','火','水','木','金']}" varStatus="i"><option value="${i.count}" ${editing.dayNo == i.count ? 'selected' : ''}>${d}曜日</option></c:forEach>
                                </select>
                            </label>
                            <c:forEach var="choice" items="${[['period','時限',weekly.periods,editing.periodId],['offering','開講科目',weekly.subjects,editing.offeringId],['staff','担当教員',weekly.staff,editing.staffId],['room','教室',weekly.rooms,editing.roomId],['layout','座席表',weekly.layouts,editing.layoutId]]}">
                                <label class="grid min-w-0 gap-2">${choice[1]}
                                    <select name="${choice[0]}" class="select w-full" required>
                                        <c:choose>
                                            <c:when test="${choice[0]=='layout'}"><option value="0">未設定（出欠入力不可）</option></c:when>
                                            <c:otherwise><option value="">選択してください</option></c:otherwise>
                                        </c:choose>
                                        <c:forEach var="item" items="${choice[2]}"><option value="${item.id}" ${choice[3] == item.id ? 'selected' : ''}><c:out value="${item.name}" /></option></c:forEach>
                                    </select>
                                </label>
                            </c:forEach>
                            <button class="btn btn-primary min-h-11" name="operation" value="${empty editing ? 'place' : 'edit'}">配置の変更内容を確認</button>
                            <c:if test="${not empty editing}"><a class="btn min-h-11" href="${weeklyUrl}?term=${term.id}&amp;template=${version.id}">編集をやめる</a></c:if>
                        </form>
                    </c:when>
                    <c:otherwise><p class="text-sm">開始済みの配置は変更できません。将来分は版を分けて登録してください。</p></c:otherwise>
                </c:choose>
            </section>
            <c:if test="${not empty weekly.weeks}">
                <details class="border-t border-base-300">
                    <summary class="cursor-pointer py-4 font-semibold">予測用授業週の設定</summary>
                    <p class="mb-4 text-sm">月曜から日曜までの完全な週のうち、長期休暇などの非授業週を選択してください。選択しなかった将来の週を授業週として保存します。</p>
                    <form action="${weeklyUrl}" method="post" class="space-y-4">
                        ${formFields}
                        <input type="hidden" name="template" value="${version.id}">
                        <div class="grid grid-cols-1 gap-2 text-sm sm:grid-cols-2 xl:grid-cols-3">
                            <c:forEach var="week" items="${weekly.weeks}">
                                <label class="flex min-h-11 items-center gap-3">
                                    <input type="checkbox" name="holiday" class="checkbox checkbox-sm" value="${week.monday}"
                                        ${week.teaching!=null and !week.teaching?'checked':''} ${week.monday.isBefore(weekly.tomorrow)?'disabled':''}>
                                    ${week.monday} 〜　${week.teaching==null?'未設定':week.teaching?'授業週':'非授業週'}
                                </label>
                            </c:forEach>
                        </div>
                        <c:if test="${!weekly.weeks.getLast().monday.isBefore(weekly.tomorrow)}">
                            <button class="btn min-h-11" name="operation" value="weeks">将来の授業週を保存</button>
                        </c:if>
                    </form>
                </details>
            </c:if>
        </c:if>
        <c:if test="${not empty weekly.templates and !term.ready}">
            <form action="${weeklyUrl}" method="post" class="space-y-3 border-t border-base-300 pt-4">
                ${formFields}
                <input type="hidden" name="template" value="${empty version?0:version.id}">
                <p class="text-sm leading-6">学期の所属・必修と選択の履修・全期間の授業配置・予測用授業週を確認してから、設定を完了してください。</p>
                <button class="btn min-h-11" name="operation" value="complete">履修と時間割の設定を完了</button>
            </form>
        </c:if>
    </c:if>
    </c:otherwise>
    </c:choose>
</div>
