<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="path" value="/app/academic/outlook" />
<c:url var="directoryUrl" value="/app/academic/students">
  <c:param name="listYear" value="${report.year}" /><c:param name="scope" value="${search.scope}" /><c:param name="q" value="${search.query}" />
</c:url>
<div class="student-info-page space-y-5">
  <header class="flex flex-wrap items-center justify-between gap-3">
    <p class="text-sm">基準日 ${report.today}　通常週の時間割から算出した概算です。進級・卒業の最終判断は教員が行います。</p>
    <a class="link underline-offset-4" href="<c:out value='${directoryUrl}' />">生徒一覧に戻る</a>
  </header>
  <form action="${path}" method="get" class="grid grid-cols-2 items-end gap-3 rounded-box bg-base-200 p-4 text-sm md:grid-cols-4">
    <label class="grid gap-1">年度
      <select name="year" class="select w-full">
        <c:forEach var="y" items="${report.years}"><option value="${y}" ${y == report.year ? 'selected' : ''}>${y}年度</option></c:forEach>
      </select>
    </label>
    <label class="grid gap-1">対象
      <select name="scope" class="select w-full">
        <option value="all">全生徒</option><option value="mine" ${search.scope == 'mine' ? 'selected' : ''}>自分が担任</option>
      </select>
    </label>
    <label class="col-span-2 grid gap-1">学籍番号・氏名・所属
      <input class="input w-full" type="search" name="q" maxlength="201" value="<c:out value='${search.query}' />">
    </label>
    <label class="grid gap-1">科目名
      <input class="input w-full" type="search" name="subject" maxlength="150" value="<c:out value='${subject}' />">
    </label>
    <label class="grid gap-1">予測状態
      <select class="select w-full" name="state">
        <option value="">すべて</option>
        <c:forEach var="item" items="${states}"><option ${item == state ? 'selected' : ''}>${item}</option></c:forEach>
      </select>
    </label>
    <label class="grid gap-1">残り必要出席率（％以上）
      <input class="input w-full" name="rate" type="number" min="0" step="1" value="<c:out value='${rate}' />">
    </label>
    <div class="flex flex-wrap gap-1">
      <button class="btn btn-primary">絞り込む</button>
      <a class="btn btn-ghost" href="${path}?year=${report.year}">解除</a>
    </div>
  </form>
  <div class="space-y-2">
    <h2 class="text-lg font-bold">${report.year}年度　科目別予測 <span class="text-sm font-normal">${report.total}件</span></h2>
    <c:choose>
      <c:when test="${empty report.rows}"><p role="status">該当する予測がありません。絞り込み条件を変更してください。</p></c:when>
      <c:otherwise>
        <p class="text-sm text-base-content/75">氏名から個票で計算の根拠を確認できます。残り予測が0コマの場合、必要出席率は算出対象外です。</p>
        <div class="overflow-x-auto">
          <table class="table tabular-nums">
            <thead><tr><th>生徒・クラス</th><th>科目</th><th>予測状態</th><th class="text-right">認定／実施</th><th class="text-right">現在の出席率</th><th class="text-right">残り必要／予測</th><th class="text-right">残り必要出席率</th></tr></thead>
            <tbody>
              <c:forEach var="row" items="${report.rows}">
                <c:set var="s" value="${row.subject}" />
                <c:url var="detail" value="/app/academic/students">
                  <c:param name="student" value="${row.student.id}" /><c:param name="tab" value="subjects" /><c:param name="year" value="${report.year}" />
                </c:url>
                <tr>
                  <th scope="row">
                    <a class="link underline-offset-4" href="<c:out value='${detail}' />"><c:out value="${row.student.name}" /></a>
                    <div class="text-xs font-normal"><c:out value="${row.student.number}" />　<c:out value="${row.student.className}" /></div>
                  </th>
                  <td><c:out value="${s.name}" /></td>
                  <td><span class="badge whitespace-nowrap ${s.getOutlook() == '達成困難' ? 'badge-error' : (s.ready ? 'badge-ghost' : 'badge-warning')}">${s.getOutlook()}</span></td>
                  <td class="text-right"><c:choose><c:when test="${s.total == 0}">実績なし</c:when><c:otherwise>${s.credited} / ${s.total}</c:otherwise></c:choose></td>
                  <td class="text-right">${s.total == 0 ? '算出対象外' : s.getPace()}${s.total == 0 ? '' : '%'}</td>
                  <c:choose>
                    <c:when test="${not s.ready}"><td colspan="2" class="text-right">設定未完了</td></c:when>
                    <c:otherwise>
                      <td class="text-right">${s.getStillRequired()} / ${s.remaining}</td>
                      <td class="text-right font-semibold">${s.remaining == 0 ? '算出対象外' : s.getRequiredRate()}${s.remaining == 0 ? '' : '%'}</td>
                    </c:otherwise>
                  </c:choose>
                </tr>
              </c:forEach>
            </tbody>
          </table>
        </div>
        <nav class="flex justify-end gap-2" aria-label="予測一覧のページ">
          <c:forEach var="idx" items="${[search.page - 1, search.page + 1]}">
            <c:if test="${idx > 0 and (idx - 1) * pageSize < report.total}">
              <c:url var="next" value="/app/academic/outlook">
                <c:param name="year" value="${report.year}" /><c:param name="scope" value="${search.scope}" /><c:param name="q" value="${search.query}" />
                <c:param name="subject" value="${subject}" /><c:param name="state" value="${state}" /><c:param name="rate" value="${rate}" /><c:param name="page" value="${idx}" />
              </c:url>
              <a class="btn btn-sm" href="<c:out value='${next}' />">${idx < search.page ? '前へ' : '次へ'}</a>
            </c:if>
          </c:forEach>
        </nav>
      </c:otherwise>
    </c:choose>
  </div>
</div>
