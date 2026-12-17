<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="isOwner" value="${sessionScope.loginUser.accountType == 'STUDENT'}" />
<c:url var="documentList" value="/app/documents/index">
    <c:param name="student" value="${documents.studentId}" />
    <c:param name="tab" value="documents" />
</c:url>
<c:url var="certificatePost" value="/app/documents/certificate" />
<div class="${isOwner?'student-career':'staff-career'} workspace-stack">
<ui:careerTabs/>
<div class="workspace-head text-sm">
  <p class="flex flex-wrap gap-x-5 gap-y-1 wrap-anywhere text-base-content/80" data-no-translate>
    <span><c:out value="${documents.profile.number}" />　<c:out value="${documents.profile.name}" /></span>
    <c:if test="${not empty documents.affiliation}">
        <span>
            <c:out value="${documents.affiliation.department}" />　<c:out value="${documents.affiliation.course}" />　${documents.affiliation.grade}年
        </span>
    </c:if>
  </p>
  <c:if test="${not isOwner}">
    <a class="link inline-flex min-h-11 items-center" href="<c:url value='/app/academic/students'/>?section=documents"
       hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-sync="#dashboard-menu:replace">生徒一覧に戻る</a>
  </c:if>
</div>
<div hx-boost="true" hx-target="#dashboard-page" hx-push-url="true" hx-swap="outerHTML show:none" hx-sync="#dashboard-menu:replace">
<c:if test="${not empty certificateMail}">
    <ui:panel id="confirm-application" title="申請内容の確認" show="${true}">
      <div hx-push-url="false">
        <%@ include file="confirmation.jspf" %>
      </div>
    </ui:panel>
</c:if>
<c:choose>
  <c:when test="${requestScope.previewReady}">
    <%@ include file="preview.jspf" %>
  </c:when>
  <c:when test="${isOwner and not empty documents.resume}">
    <section class="workspace-panel resume-editor" hx-boost="false">
        <c:set var="draft" value="${empty submittedResume ? documents.resume : submittedResume}" />
        <%@ include file="resume.jspf" %>
    </section>
  </c:when>
  <c:otherwise>
<c:if test="${not isOwner and not empty documents.resume}">
    <ui:panel id="edit-resume" title="${documents.resume.id == 0 ? '履歴書を新しく作成' : '履歴書を編集'}" show="${true}">
        <div hx-boost="false">
        <c:set var="draft" value="${empty submittedResume ? documents.resume : submittedResume}" />
        <%@ include file="resume.jspf" %>
        </div>
    </ui:panel>
</c:if>
        <div class="${isOwner ? 'document-desks' : 'max-w-2xl'}">
            <section class="workspace-panel @container" aria-labelledby="resume-list-title">
                <div class="workspace-head mb-4">
                    <h2 id="resume-list-title">履歴書</h2>
                    <a href="<c:out value='${documentList}' />&amp;resume=new" class="btn btn-primary min-h-11">
                        <svg aria-hidden="true" class="size-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M5 12h14M12 5v14"/></svg>
                        新しく作成
                    </a>
                </div>
                <c:if test="${resumeSaved}">
                    <p class="alert alert-soft alert-success mb-4" role="status">履歴書を保存しました。</p>
                </c:if>
                <form action="<c:url value='/app/documents/index' />" method="get"
                      class="mb-4 grid grid-cols-[minmax(0,1fr)_auto] items-end gap-2 @md:grid-cols-[minmax(0,1fr)_12rem_auto]">
                    <input type="hidden" name="student" value="${documents.studentId}">
                    <input type="hidden" name="tab" value="documents">
                    <label class="col-span-full min-w-0 text-sm font-semibold @md:col-span-1">タイトル
                        <input class="input mt-1 w-full text-base font-normal" type="search" name="q" value="<c:out value='${param.q}' />">
                    </label>
                    <label class="min-w-0 text-sm font-semibold">並べ替え
                        <select name="sort" class="select mt-1 w-full text-base font-normal">
                            <option value="date">記載日の新しい順</option>
                            <option value="title" ${param.sort == 'title' ? 'selected' : ''}>タイトル順</option>
                        </select>
                    </label>
                    <button class="btn min-h-11">検索</button>
                </form>
                <c:if test="${not empty param.q}">
                    <a class="link mb-3 inline-flex min-h-11 items-center text-sm" href="<c:out value='${documentList}' />">すべての履歴書を表示</a>
                </c:if>
                <c:choose>
                    <c:when test="${empty documents.resumes}">
                        <p class="border-t border-base-300 pt-4 text-sm leading-6" role="status">
                            ${empty param.q ? '保存した履歴書はありません。タイトルだけでも保存できます。' : '該当する履歴書がありません。別のタイトルで検索してください。'}
                        </p>
                    </c:when>
                    <c:otherwise>
                        <ul class="divide-y divide-base-300 border-t border-base-300">
                            <c:forEach var="item" items="${documents.resumes}">
                                <li class="grid items-center gap-3 px-2 py-4 focus-within:bg-primary/5 hover:bg-primary/5 motion-safe:transition-colors @md:grid-cols-[minmax(0,1fr)_auto]">
                                    <div class="min-w-0 wrap-anywhere">
                                        <p id="resume-title-${item.id}" class="font-semibold" data-no-translate><c:out value="${item.title}" /></p>
                                        <p class="mt-1 text-sm text-base-content/80">記載日　<span class="tabular-nums"><c:out value="${item.writtenOn}" default="未入力" /></span></p>
                                    </div>
                                    <div class="grid grid-cols-2 gap-2 @md:flex">
                                        <a href="<c:out value='${documentList}' />&amp;resume=${item.id}" class="btn min-h-11"
                                           aria-describedby="resume-title-${item.id}">編集</a>
                                        <a href="<c:out value='${documentList}' />&amp;resume=${item.id}&amp;preview=1" class="btn btn-outline min-h-11"
                                           aria-describedby="resume-title-${item.id}">プレビュー</a>
                                    </div>
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </section>
            <c:if test="${isOwner}">
                <section class="workspace-panel space-y-3" aria-labelledby="certificate-title">
                    <div class="workspace-head"><h2 id="certificate-title">証明書</h2></div>
                    <p class="text-sm leading-6">成績証明書・卒業見込み証明書を申請できます。文面を確認し、Gmailで担当者に送信してください。</p>
                    <c:choose>
                        <c:when test="${empty certificateBlock}">
                            <button class="btn min-h-11 w-full" type="button" data-dialog="apply-certificate" aria-haspopup="dialog">証明書を申請</button>
                        </c:when>
                        <c:otherwise>
                            <p class="alert alert-soft alert-warning" role="status"><c:out value="${certificateBlock}" /></p>
                        </c:otherwise>
                    </c:choose>
                    <ui:panel id="apply-certificate" title="証明書申請" show="${certificateBlocked or not empty certificateError or param.mode=='edit'}">
                        <div hx-push-url="false"><%@ include file="certificate.jspf" %></div>
                    </ui:panel>
                </section>
            </c:if>
        </div>
  </c:otherwise>
</c:choose>
</div>
</div>
