<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="url" value="/app/settings/master-edit" />
<c:url var="settingsUrl" value="/app/settings/index" />
<c:set var="currentTab" value="${editor.kind.tab}" />
<c:set var="key" value="${editor.kind.key}" />
<div class="settings-page workspace-stack">
<%@ include file="tabs.jspf" %>
<div class="workspace-panel">
<a class="link inline-flex min-h-11 items-center text-sm underline-offset-4" href="${settingsUrl}?tab=${currentTab}">設定・新規登録に戻る</a>
<c:if test="${not empty masterError}">
    <p class="alert alert-error alert-soft mt-4" role="alert" tabindex="-1" autofocus><c:out value="${masterError}" /></p>
</c:if>
<c:if test="${not empty masterNotice}">
    <p class="alert alert-success alert-soft mt-4" role="status"><c:out value="${masterNotice}" /></p>
</c:if>
<c:if test="${currentTab == 'curriculum'}">
    <nav class="mt-2 flex flex-wrap gap-2" aria-label="訂正する項目">
        <c:forEach var="item" items="${kinds}">
            <c:if test="${item.tab == currentTab}">
                <a class="btn min-h-11 ${item.key == key ? 'btn-active font-bold' : ''}" aria-current="${item.key == key ? 'page' : 'false'}"
                   href="${url}?kind=${item.key}">${item.label}</a>
            </c:if>
        </c:forEach>
    </nav>
</c:if>
<p class="mt-5 max-w-2xl text-sm leading-6">
    <c:choose>
        <c:when test="${key == 'room'}">登録済みの授業には当時の教室名が残ります。座席表や時間割に使用中の教室は名称のみ変更できます。</c:when>
        <c:when test="${key == 'qualification'}">受験記録がある資格は当時の名称を残します。改称後の名称は新しく登録してください。</c:when>
        <c:otherwise>作成済みの年度課程・年度科目には当時の名称が残ります。名称の変更は今後登録する課程や科目に反映されます。</c:otherwise>
    </c:choose>
</p>
<form method="get" action="${url}" class="my-5 flex flex-wrap items-end gap-3">
    <input type="hidden" name="kind" value="${key}">
    <label class="min-w-0 basis-full text-sm font-semibold sm:flex-1">名称・条件
        <input type="search" class="input mt-2 h-11 w-full text-base font-normal" value="<c:out value='${editor.query}' />" name="q">
    </label>
    <label class="text-sm font-semibold">並べ替え
        <select class="select mt-2 block h-11 w-auto text-base font-normal" name="sort">
            <option value="name">名称順</option>
            <option value="newest" ${editor.newest ? 'selected' : ''}>登録の新しい順</option>
        </select>
    </label>
    <button class="btn btn-primary min-h-11">検索</button>
    <a href="${url}?kind=${key}" class="btn btn-ghost min-h-11">解除</a>
</form>
<h2 class="mb-3 text-base font-bold"><span>${editor.kind.label}</span><span>一覧</span>　<span class="font-normal text-sm" role="status"><span>${editor.rows.size()}</span>件</span></h2>
<c:if test="${empty editor.rows}"><p>該当する項目がありません。</p></c:if>
<ul class="divide-y divide-base-300 border-y border-base-300">
    <c:forEach var="row" items="${editor.rows}">
        <li data-master-row>
                <div class="flex flex-wrap items-center gap-2 py-3 text-sm wrap-anywhere">
                    <strong class="text-base" id="master-name-${row.id}" data-no-translate><c:out value="${row.name}" /></strong>
                    <c:if test="${empty row.readOnlyReason}">
                        <span role="status"><span class="settings-warning ms-2 font-semibold" data-unsaved hidden>未保存</span></span>
                    </c:if>
                    <span class="grow text-base-content/80" data-no-translate><c:out value="${row.detail}" /></span>
                    <button type="button" class="btn" data-dialog="edit-${row.id}">${empty row.readOnlyReason ? '編集' : '参照のみ'}</button>
                </div>
                <dialog class="modal" id="edit-${row.id}" aria-labelledby="edit-name-${row.id}">
                <div class="modal-box">
                <h3 class="mb-4 text-lg font-bold" id="edit-name-${row.id}" data-no-translate><c:out value="${row.name}" /></h3>
                <c:choose>
                    <c:when test="${not empty row.readOnlyReason}">
                        <p class="mb-4 text-sm leading-6"><c:out value="${row.readOnlyReason}" /></p>
                    </c:when>
                    <c:otherwise>
                        <c:if test="${not empty row.fixedValueReason}">
                            <p class="mb-3 text-sm leading-6"><c:out value="${row.fixedValueReason}" /></p>
                        </c:if>
                        <form action="${url}" method="post" class="mb-5 flex flex-wrap items-end gap-4 text-sm" aria-labelledby="master-name-${row.id}" data-master-edit>
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <input type="hidden" name="kind" value="${key}">
                            <input type="hidden" name="id" value="${row.id}">
                            <input type="hidden" name="version" value="${row.version}">
                            <input type="hidden" name="q" value="<c:out value='${editor.query}' />">
                            <input type="hidden" name="sort" value="${editor.newest ? 'newest' : 'name'}">
                            <label class="grid w-full max-w-md gap-2 font-semibold">${editor.kind.label}名
                                <input class="input h-11 w-full text-base font-normal" name="name" required maxlength="${editor.kind.limit}" value="<c:out value='${row.name}' />">
                            </label>
                            <c:choose>
                                <c:when test="${not empty row.fixedValueReason}">
                                    <input type="hidden" name="value" value="<c:out value='${row.value}' />">
                                </c:when>
                                <c:when test="${key == 'course'}">
                                    <label class="grid w-full max-w-72 gap-2 font-semibold">所属学科
                                        <select class="select h-11 w-full text-base font-normal" name="value" required>
                                            <c:forEach var="department" items="${editor.departments}">
                                                <option data-no-translate value="${department.id}" ${department.id == row.value ? 'selected' : ''}><c:out value="${department.name}" /></option>
                                            </c:forEach>
                                        </select>
                                    </label>
                                </c:when>
                                <c:when test="${key == 'subject' or key == 'room'}">
                                    <label class="grid gap-2 font-semibold">${key == 'room' ? '用途' : '科目区分'}
                                        <select class="select h-11 w-auto text-base font-normal" name="value" required>
                                            <c:forEach var="option" items="${key == 'room' ? [['CLASS','授業'],['SELECTION','選考予約']] : [['SUBJECT','通常科目'],['HR','朝HR']]}">
                                                <option value="${option[0]}" ${row.value == option[0] ? 'selected' : ''}>${option[1]}</option>
                                            </c:forEach>
                                        </select>
                                    </label>
                                </c:when>
                            </c:choose>
                            <button class="btn btn-primary min-h-11" aria-describedby="master-name-${row.id}">変更を保存する</button>
                        </form>
                    </c:otherwise>
                </c:choose>
                <form method="dialog" class="modal-action"><button class="btn">閉じる</button></form>
                </div>
                </dialog>
        </li>
    </c:forEach>
</ul>
</div>
</div>
