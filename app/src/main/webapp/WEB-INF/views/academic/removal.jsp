<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="target" value="${removal.target}"/>
<c:url var="back" value="/app/academic/students"><c:param name="student" value="${target.student}"/></c:url>
<div class="max-w-3xl space-y-6" hx-boost="false">
  <section class="space-y-2">
    <h2 class="text-xl font-bold wrap-anywhere" data-no-translate><c:out value="${target.name}"/>　<span class="text-base font-normal"><c:out value="${target.number}"/></span></h2>
    <p class="text-sm">${target.exit}　${target.kind=='GRADUATED'?'卒業':'退学'}　アカウント停止済み</p>
    <p class="border-l-4 border-error py-1 pl-3 text-sm leading-6">本人のアカウント、学籍、出欠、成績、応募、履歴書、保存した写真をまとめて削除します。操作後は元に戻せません。ほかの生徒の記録や、共通の授業・企業・科目は残ります。</p>
  </section>
  <section>
    <h2 class="mb-3 text-lg font-bold">記録 ${removal.rows}件・写真ファイル ${removal.files}件</h2>
    <dl class="grid gap-x-8 text-sm sm:grid-cols-2">
      <c:forEach var="entry" items="${removal.items}">
        <div class="flex justify-between gap-3 border-t border-base-300 py-2">
          <dt>${entry.label}</dt><dd class="tabular-nums">${entry.count}件</dd>
        </div>
      </c:forEach>
    </dl>
    <p class="mt-2 text-sm text-base-content/80">写真ファイルの件数には差し替え前の保存分も含みます。共通のアイコンと同梱のデモ画像は除きます。</p>
  </section>
  <form action="<c:url value='/app/academic/removal'/>" method="post" autocomplete="off" class="space-y-4 border-t border-base-300 pt-5 text-sm">
    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
    <input type="hidden" name="student" value="${target.student}">
    <input type="hidden" name="ticket" value="${ticket}">
    <label class="grid gap-2 font-semibold">確認のため本人の学籍番号を入力
      <input class="input h-11 w-full max-w-72" name="number" maxlength="30" required>
    </label>
    <label class="flex min-h-11 items-center gap-3"><input class="checkbox checkbox-sm" name="confirmed" value="yes" type="checkbox" required>削除する生徒と記録の件数を確認しました</label>
    <div class="flex flex-wrap items-center gap-3">
      <a class="btn min-h-11" href="<c:out value='${back}'/>">削除せず個票へ戻る</a>
      <button class="btn btn-error min-h-11">本人の記録をすべて削除</button>
    </div>
  </form>
</div>
