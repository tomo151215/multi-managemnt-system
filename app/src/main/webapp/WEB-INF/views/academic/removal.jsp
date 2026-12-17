<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="target" value="${removal.target}"/>
<c:url var="back" value="/app/academic/students"><c:param name="student" value="${target.student}"/></c:url>
<div class="student-info-page workspace-stack max-w-3xl" hx-boost="false">
  <section class="space-y-2">
    <h2 class="text-xl font-bold wrap-anywhere" data-no-translate><c:out value="${target.name}"/>　<span class="text-base font-normal"><c:out value="${target.number}"/></span></h2>
    <p class="text-sm">${target.exit}　<span>${target.kind=='GRADUATED'?'卒業':'退学'}</span>　<span>アカウント停止済み</span></p>
    <p id="removal-warning" class="rounded-field border border-error/40 bg-error/10 p-3 text-sm font-semibold leading-6" data-kind="ABSENT">本人のアカウント、学籍、出欠、成績、応募、履歴書、保存した写真をまとめて削除します。操作後は元に戻せません。ほかの生徒の記録や、共通の授業・企業・科目は残ります。</p>
  </section>
  <section class="workspace-panel">
    <h2 class="mb-3 text-lg font-bold"><span>記録</span> ${removal.rows} <span>件</span> ／ <span>写真ファイル</span> ${removal.files} <span>件</span></h2>
    <dl class="grid gap-x-8 text-sm sm:grid-cols-2">
      <c:forEach var="entry" items="${removal.items}">
        <div class="flex justify-between gap-3 border-t border-base-300 py-2">
          <dt>${entry.label}</dt><dd class="tabular-nums">${entry.count} <span>件</span></dd>
        </div>
      </c:forEach>
    </dl>
    <p class="mt-2 text-sm text-base-content/80">写真ファイルの件数には差し替え前の保存分も含みます。共通のアイコンと同梱のデモ画像は除きます。</p>
  </section>
  <form data-check-target action="<c:url value='/app/academic/removal'/>" method="post" autocomplete="off" class="workspace-panel space-y-4 text-sm">
    <p id="removal-target" class="font-semibold wrap-anywhere tabular-nums"><span class="block mb-1 text-base" data-no-translate><c:out value="${target.number}"/>　<c:out value="${target.name}"/></span><span>記録</span> ${removal.rows} <span>件</span> ／ <span>写真ファイル</span> ${removal.files} <span>件</span></p>
    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
    <input type="hidden" name="student" value="${target.student}">
    <input type="hidden" name="ticket" value="${ticket}">
    <label class="grid gap-2 font-semibold">確認のため本人の学籍番号を入力
      <input class="input h-11 w-full max-w-72" aria-describedby="removal-target" name="number" maxlength="30" required>
    </label>
    <label class="flex min-h-11 cursor-pointer items-center gap-3"><input class="checkbox checkbox-error" aria-describedby="removal-target" name="confirmed" value="yes" type="checkbox" required>削除する生徒と記録の件数を確認しました</label>
    <div class="flex flex-col gap-4 border-t border-base-300 pt-4 sm:flex-row sm:flex-wrap sm:items-center sm:justify-between">
      <a class="btn min-h-11" href="<c:out value='${back}'/>">削除せず個票へ戻る</a>
      <button class="btn btn-error min-h-11" aria-describedby="removal-target removal-warning">本人の記録をすべて削除</button>
    </div>
  </form>
</div>
