<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="e" value="${enrollment}" />
<c:set var="term" value="${e.term}" />
<c:set var="course" value="${e.course}" />
<c:set var="editable" value="${empty e.readOnlyReason}" />
<c:set var="correction" value="${e.isCorrection()}" />
<c:choose>
  <c:when test="${settingsEnrollment}">
    <c:url var="path" value="/app/settings/enrollment" />
    <c:url var="profile" value="/app/settings/enrollment">
      <c:param name="year" value="${setupYear}" />
      <c:param name="term" value="${term.id}" />
      <c:param name="page" value="${search.page}" />
      <c:param name="q" value="${search.query}" />
    </c:url>
    <c:set var="directoryFields">
      <input type="hidden" name="year" value="${setupYear}">
      <input type="hidden" name="page" value="${search.page}">
      <input type="hidden" name="q" value="<c:out value='${search.query}'/>">
    </c:set>
    <c:url var="studentPath" value="/app/settings/enrollment">
      <c:param name="student" value="${e.student.id}" />
      <c:param name="year" value="${setupYear}" />
      <c:param name="page" value="${search.page}" />
      <c:param name="q" value="${search.query}" />
    </c:url>
  </c:when>
  <c:otherwise>
    <c:url var="path" value="/app/academic/enrollment" />
    <c:url var="profile" value="/app/academic/students"><c:param name="student" value="${e.student.id}" /></c:url>
    <c:url var="studentPath" value="/app/academic/enrollment"><c:param name="student" value="${e.student.id}" /></c:url>
  </c:otherwise>
</c:choose>
<div class="student-info-page workspace-stack" hx-boost="false">
  <div class="workspace-head">
    <h2 class="text-xl font-bold wrap-anywhere" data-no-translate><span class="me-2 text-base font-normal tabular-nums"><c:out value="${e.student.number}" /></span><c:out value="${e.student.name}" /></h2>
    <a href="<c:out value='${profile}' />" class="link inline-flex min-h-11 items-center underline-offset-4">${settingsEnrollment?'生徒の検索結果に戻る':'生徒個票に戻る'}</a>
  </div>
  <c:if test="${enrollmentSaved}"><p class="alert alert-success" role="status">所属・履修を保存しました。</p></c:if>
  <c:if test="${not empty term}">
    <section class="workspace-panel space-y-4 wrap-anywhere">
      <h2 class="flex flex-wrap items-baseline gap-x-2 gap-y-1 text-lg font-bold tabular-nums"><span>${term.year}年度</span> <span>${term.number == 1 ? '前期' : '後期'}</span> <span class="text-sm font-normal text-base-content/80">${term.start} 〜 ${term.end}</span></h2>
      <c:if test="${not editable}"><p class="text-sm text-base-content/75"><c:out value="${e.readOnlyReason}" /></p></c:if>
      <c:if test="${editable and term.courseId != 0}">
        <ui:taskPanel id="enrollment-correction" title="所属・在籍区分を訂正">
          <div class="space-y-3">
            <p class="text-sm font-semibold">
              <bdi data-no-translate><c:out value="${e.student.number}" />　<c:out value="${e.student.name}" /></bdi>
              <span>${term.year}年度</span> <span>${term.number == 1 ? '前期' : '後期'}</span>
            </p>
            <p class="text-sm">学期開始前で出欠や成績の実績がない場合に訂正できます。教育課程の変更時は選択科目を選び直してください。</p>
            <%@ include file="enrollment-course.jspf" %>
          </div>
        </ui:taskPanel>
      </c:if>
      <c:choose>
        <c:when test="${not empty course}">
          <c:if test="${correction}">
            <p class="text-sm">訂正前　<bdi data-no-translate><c:out value="${term.label}" /></bdi>　${term.status == 'LEAVE' ? '休学' : '在籍'}</p>
          </c:if>
          <p class="font-semibold ${correction ? 'rounded-field bg-primary/10 p-3' : ''}">${correction ? '訂正後　' : ''}<bdi data-no-translate><c:out value="${course.label}" /></bdi>　${e.status == 'LEAVE' ? '休学' : '在籍'}</p>
          <c:if test="${correction}">
            <c:if test="${not empty e.previous}">
              <p class="text-sm bg-warning/15 rounded-lg p-3">取り消す履修　
                <c:forEach var="old" items="${e.previous}" varStatus="i">${i.first ? '' : '、'}<bdi data-no-translate><c:out value="${old.name}" /></bdi></c:forEach>
              </p>
            </c:if>
            <a class="link text-sm underline-offset-4" href="<c:out value='${studentPath}'/>&amp;term=${term.id}">訂正をやめて元の所属に戻る</a>
          </c:if>
          <c:if test="${term.courseId == 0}">
            <a class="link text-sm underline-offset-4" href="<c:out value='${studentPath}'/>&amp;term=${term.id}">所属を選び直す</a>
          </c:if>
          <c:if test="${not course.homeroomReady or not course.enrollmentReady or not course.timetableReady or empty e.subjects}">
            <p class="text-sm font-semibold text-base-content bg-warning/15 rounded-lg p-3">
              設定未完了　${course.homeroomReady ? '' : '担任　'}${course.enrollmentReady ? '' : '履修　'}${course.timetableReady ? '' : '時間割　'}${empty e.subjects ? '開講科目' : ''}
            </p>
          </c:if>
          <form data-check-target method="post" action="${path}" class="space-y-4">
            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}' />">
            ${directoryFields}
            <input type="hidden" name="student" value="${e.student.id}">
            <input type="hidden" name="term" value="${term.id}">
            <input type="hidden" name="course" value="${course.id}">
            <input type="hidden" name="status" value="${e.status}">
            <input type="hidden" name="revision" value="${e.revision}">
            <c:choose>
              <c:when test="${e.status == 'LEAVE'}"><p>休学期間は所属のみを記録し、履修を登録しません。</p></c:when>
              <c:otherwise>
                <c:if test="${editable}"><p class="text-sm">必修は保存時に自動登録します。選択科目はチェックを外して保存すると履修を取り消します。</p></c:if>
                <div class="overflow-x-auto" role="region" tabindex="0" aria-label="科目ごとの履修状況">
                <table class="table">
                  <thead><tr><th>科目名</th><th>区分</th><th>履修</th></tr></thead>
                  <tbody>
                    <c:forEach var="s" items="${e.subjects}">
                      <tr class="focus-within:bg-base-200 has-checked:bg-primary/10 motion-safe:transition-colors motion-safe:duration-(--ui-quick)">
                        <th scope="row" class="wrap-anywhere font-medium"><bdi data-no-translate><c:out value="${s.name}" /></bdi></th>
                        <td class="whitespace-nowrap">${s.id == 0 ? '未設定' : (s.requirement == 'REQUIRED' ? '必修' : '選択')}</td>
                        <td>
                          <c:choose>
                            <c:when test="${s.id == 0}">開講設定未完了</c:when>
                            <c:when test="${editable and s.requirement == 'ELECTIVE'}">
                              <label class="inline-flex min-h-11 items-center gap-2 cursor-pointer whitespace-nowrap py-1 has-checked:font-semibold">
                                <input type="checkbox" class="checkbox checkbox-primary" name="elective" value="${s.id}" ${s.enrolled ? 'checked' : ''}>
                                <span class="sr-only"><bdi data-no-translate><c:out value="${s.name}" /></bdi>　</span>履修する
                              </label>
                            </c:when>
                            <c:when test="${s.enrolled}">登録済み</c:when>
                            <c:when test="${s.requirement == 'REQUIRED'}">${editable ? '自動登録' : '設定未完了'}</c:when>
                            <c:otherwise>未選択</c:otherwise>
                          </c:choose>
                        </td>
                      </tr>
                    </c:forEach>
                  </tbody>
                </table>
                </div>
              </c:otherwise>
            </c:choose>
            <c:if test="${editable and (correction or term.courseId == 0 or e.status == 'ENROLLED')}">
              <p class="text-sm">未確定の授業名簿も履修に合わせて更新します。出欠や成績の実績を取り消す変更はできません。</p>
              <p id="enrollment-target" class="border-t border-base-300 pt-4 text-sm font-semibold leading-6"><span data-no-translate><c:out value="${e.student.number}"/>　<c:out value="${e.student.name}"/></span>　<span>${term.year}年度</span> <span>${term.number == 1 ? '前期' : '後期'}</span><br><bdi data-no-translate><c:out value="${course.label}"/></bdi>　<span>${e.status == 'LEAVE' ? '休学' : '在籍'}</span></p>
              <label class="flex min-h-11 cursor-pointer items-center gap-3"><input type="checkbox" class="checkbox" aria-describedby="enrollment-target" name="confirmed" value="yes" required>学期、所属、履修内容を確認しました</label>
              <button class="btn btn-primary min-h-11 w-full sm:w-auto" aria-describedby="enrollment-target">${term.courseId == 0 ? '所属を登録する' : (correction ? '所属と履修を訂正する' : '履修を保存する')}</button>
            </c:if>
          </form>
        </c:when>
        <c:when test="${not editable}"><p>所属は未登録です。</p></c:when>
        <c:when test="${empty e.courses}"><p>設定未完了です。この学期の教育課程がありません。</p></c:when>
        <c:otherwise>
          <p class="text-sm">進級・留年・転科後の学年とコースを選んでください。復学する場合は「在籍」を選びます。</p>
          <%@ include file="enrollment-course.jspf" %>
        </c:otherwise>
      </c:choose>
    </section>
  </c:if>
  <section class="workspace-panel space-y-2">
    <h2 class="text-lg font-bold">学期別の所属</h2>
    <p class="text-sm text-base-content/75">学期を選ぶと履修内容を確認できます。所属の追加と履修の変更は学期開始前までです。</p>
    <c:if test="${empty e.terms}"><p>設定未完了です。学期が登録されていません。</p></c:if>
    <ul class="enrollment-terms divide-y divide-base-300">
      <c:forEach var="t" items="${e.terms}">
        <c:if test="${not settingsEnrollment or t.year==setupYear}">
        <li>
          <a class="grid items-center gap-x-4 gap-y-1 py-3 hover:bg-base-200"
             href="<c:out value='${studentPath}'/>&amp;term=${t.id}" ${term.id == t.id ? 'aria-current="page"' : ''}>
            <span class="link font-semibold underline-offset-4"><span>${t.year}年度</span> <span>${t.number == 1 ? '前期' : '後期'}</span></span>
            <span class="text-sm tabular-nums">${t.start} 〜 ${t.end}</span>
            <span class="wrap-anywhere" data-no-translate><c:out value="${t.label}" /></span>
            <span class="ml-auto text-sm ${empty t.status?'quiet':'font-semibold'}">${empty t.status ? '未登録' : (t.status == 'LEAVE' ? '休学' : '在籍')}</span>
          </a>
        </li>
        </c:if>
      </c:forEach>
    </ul>
  </section>
</div>
