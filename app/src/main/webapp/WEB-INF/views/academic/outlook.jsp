<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="path" value="/app/academic/outlook" />
<c:url var="directoryUrl" value="/app/academic/students">
  <c:param name="listYear" value="${report.year}" /><c:param name="scope" value="${search.scope}" /><c:param name="q" value="${search.query}" />
</c:url>
<div class="student-info-page workspace-stack">
  <header class="workspace-head">
    <p class="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
      <span class="whitespace-nowrap font-semibold"><span>基準日</span> <time>${report.today}</time></span>
      <span class="quiet">通常週の時間割から算出した概算です。進級・卒業の最終判断は教員が行います。</span>
    </p>
    <a class="link underline-offset-4" href="<c:out value='${directoryUrl}' />">生徒一覧に戻る</a>
  </header>
  <form action="${path}" method="get" class="workspace-panel directory-filters grid grid-cols-2 items-end gap-3 text-sm md:grid-cols-4">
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
        <c:forEach var="item" items="${states}"><option value="${item}" ${item == state ? 'selected' : ''}>${item}</option></c:forEach>
      </select>
    </label>
    <label class="grid gap-1">残り必要出席率（％以上）
      <input class="input w-full" name="rate" type="number" min="0" step="1" value="<c:out value='${rate}' />">
    </label>
    <div class="flex flex-wrap gap-2 max-sm:col-span-2 max-sm:*:flex-1">
      <button class="btn btn-primary">絞り込む</button>
      <a class="btn btn-ghost" href="${path}?year=${report.year}">解除</a>
    </div>
  </form>
  <div class="space-y-2">
    <h2 id="outlook-heading" class="text-lg font-bold"><span>${report.year}年度</span> <span>科目別予測</span> <span class="quiet font-normal">${report.total} <span>件</span></span></h2>
    <c:choose>
      <c:when test="${empty report.rows}"><p role="status">該当する予測がありません。絞り込み条件を変更してください。</p></c:when>
      <c:otherwise>
        <p class="text-sm text-base-content/75">氏名から個票で計算の根拠を確認できます。残り予測が0コマの場合、必要出席率は算出対象外です。</p>
        <div class="workspace-panel directory-sheet overflow-x-auto" tabindex="0" role="region" aria-labelledby="outlook-heading">
          <table class="table outlook-table tabular-nums" aria-labelledby="outlook-heading">
            <thead><tr><th scope="col">生徒・クラス</th><th scope="col">科目</th><th scope="col">予測状態</th><th scope="col" class="text-right">認定／実施</th><th scope="col" class="text-right">現在の出席率</th><th scope="col" class="text-right">残り必要／予測</th><th scope="col" class="text-right">残り必要出席率</th></tr></thead>
            <tbody>
              <c:forEach var="row" items="${report.rows}">
                <c:set var="s" value="${row.subject}" />
                <c:url var="detail" value="/app/academic/students">
                  <c:param name="section" value="attendance" />
                  <c:param name="scope" value="${search.scope}" /><c:param name="q" value="${search.query}" />
                  <c:param name="listYear" value="${report.year}" />
                  <c:param name="student" value="${row.student.id}" /><c:param name="tab" value="subjects" /><c:param name="year" value="${report.year}" />
                </c:url>
                <tr class="hover:bg-base-200/60 focus-within:bg-base-200/60">
                  <th scope="row" data-no-translate>
                    <a class="link underline-offset-4" href="<c:out value='${detail}' />"><c:out value="${row.student.name}" /></a>
                    <div class="quiet font-normal"><c:out value="${row.student.number}" />　<c:out value="${row.student.className}" /></div>
                  </th>
                  <td data-no-translate><c:out value="${s.name}" /></td>
                  <td><span class="badge tone-chip" data-kind="${{'達成困難':'ABSENT','年度確定・基準未満':'ABSENT','年度確定・基準以上':'PRESENT','見込み必要数達成':'PRESENT','達成見込みあり':'LESSON','設定未完了':'LATE','実績なし':'UNSET'}[s.getOutlook()]}">${s.getOutlook()}</span></td>
                  <td class="text-right"><span class="quiet">認定／実施</span><c:choose><c:when test="${s.total == 0}">実績なし</c:when><c:otherwise>${s.credited} / ${s.total}</c:otherwise></c:choose></td>
                  <td class="text-right"><span class="quiet">現在の出席率</span>${s.total == 0 ? '算出対象外' : s.getPace()}${s.total == 0 ? '' : '%'}</td>
                  <c:choose>
                    <c:when test="${not s.ready}"><td colspan="2" class="text-right">設定未完了</td></c:when>
                    <c:otherwise>
                      <td class="text-right"><span class="quiet">残り必要／予測</span>${s.getStillRequired()} / ${s.remaining}</td>
                      <td class="text-right ${s.remaining == 0 ? 'quiet' : 'font-bold'}"><span class="quiet font-normal">残り必要出席率</span>${s.remaining == 0 ? '算出対象外' : s.getRequiredRate()}${s.remaining == 0 ? '' : '%'}</td>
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
