<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="isOwner" value="${sessionScope.loginUser.accountType == 'STUDENT'}" />
<c:url var="documentList" value="/app/documents/index">
    <c:param name="student" value="${documents.studentId}" />
    <c:param name="tab" value="documents" />
</c:url>
<c:url var="certificatePost" value="/app/documents/certificate" />
<div class="${isOwner?'student-career':''}">
<nav class="tabs tabs-border mb-6 flex-wrap" aria-label="就職活動メニュー" hx-boost="true" hx-target="#dashboard-page" hx-swap="outerHTML show:none" hx-push-url="true" hx-sync="#dashboard-menu:replace">
    <c:url var="jobsUrl" value="${isOwner?'/app/career/applications':'/app/career/overview'}"/>
    <a class="tab min-h-11" href="${jobsUrl}">${isOwner?'応募・選考':'進捗・統計'}</a>
    <c:if test="${not isOwner}"><a class="tab min-h-11" href="${jobsUrl}?tab=teacher-reservation">会場予約</a></c:if>
    <c:choose><c:when test="${isOwner}"><span class="tab tab-active min-h-11 font-bold" aria-current="page">履歴書・証明書</span></c:when>
      <c:otherwise><a href="<c:url value='/app/academic/students'/>?section=documents" class="tab tab-active min-h-11 font-bold">生徒の履歴書</a></c:otherwise>
    </c:choose>
</nav>
<p class="mb-6 wrap-anywhere text-sm text-base-content/80" data-no-translate>
    <c:out value="${documents.profile.number}" />　<c:out value="${documents.profile.name}" />
    <c:if test="${not empty documents.affiliation}">
        <span class="mt-1 block">
            <c:out value="${documents.affiliation.department}" />　<c:out value="${documents.affiliation.course}" />　${documents.affiliation.grade}年
        </span>
    </c:if>
</p>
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
    <ui:panel id="edit-resume" title="履歴書" show="${true}">
        <div hx-boost="false">
        <c:set var="draft" value="${empty submittedResume ? documents.resume : submittedResume}" />
        <%@ include file="resume.jspf" %>
        </div>
    </ui:panel>
</c:if>
        <div class="${isOwner ? 'document-desks' : 'max-w-2xl'}">
            <section class="workspace-panel" aria-labelledby="resume-list-title">
                <div class="mb-5 flex flex-wrap items-center justify-between gap-3">
                    <h2 id="resume-list-title" class="text-xl font-bold">履歴書</h2>
                    <a href="<c:out value='${documentList}' />&amp;resume=new" class="btn btn-primary">新しく作成</a>
                </div>
                <c:if test="${resumeSaved}">
                    <p class="alert alert-soft alert-success mb-4" role="status">履歴書を保存しました。</p>
                </c:if>
                <form action="<c:url value='/app/documents/index' />" class="mb-4 flex flex-wrap items-end gap-2" method="get">
                    <input type="hidden" name="student" value="${documents.studentId}">
                    <input type="hidden" name="tab" value="documents">
                    <label class="min-w-36 flex-1 text-sm font-semibold">タイトル
                        <input class="input mt-2 w-full text-base font-normal" type="search" name="q" value="<c:out value='${param.q}' />">
                    </label>
                    <label class="text-sm font-semibold">並べ替え
                        <select name="sort" class="select mt-2 block w-auto text-base font-normal">
                            <option value="date">記載日の新しい順</option>
                            <option value="title" ${param.sort == 'title' ? 'selected' : ''}>タイトル順</option>
                        </select>
                    </label>
                    <button class="btn">検索</button>
                </form>
                <c:choose>
                    <c:when test="${empty documents.resumes}">
                        <p class="border-t border-base-300 py-5 text-sm leading-6">
                            ${empty param.q ? '保存した履歴書はありません。タイトルだけでも保存できます。' : '該当する履歴書がありません。タイトルを変更してください。'}
                        </p>
                    </c:when>
                    <c:otherwise>
                        <ul class="divide-y divide-base-300 border-y border-base-300">
                            <c:forEach var="item" items="${documents.resumes}">
                                <li class="flex flex-wrap items-center justify-between gap-3 py-4">
                                    <div class="min-w-0 wrap-anywhere">
                                        <p class="font-semibold" data-no-translate><c:out value="${item.title}" /></p>
                                        <p class="mt-1 text-sm text-base-content/80">記載日　<c:out value="${item.writtenOn}" default="未入力" /></p>
                                    </div>
                                    <div class="flex flex-wrap items-center gap-2">
                                    <a href="<c:out value='${documentList}' />&amp;resume=${item.id}&amp;preview=1" class="btn">プレビュー</a>
                                    <a href="<c:out value='${documentList}' />&amp;resume=${item.id}" class="btn shrink-0"
                                       aria-label="<c:out value='${item.title}' />を編集する">編集</a>
                                    </div>
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </section>
            <c:if test="${isOwner}">
                <div class="workspace-panel certificate-desk space-y-4">
                    <h2 class="text-xl font-bold">証明書</h2>
                    <p class="quiet">成績証明書・卒業見込み証明書の申請文面を作成します。</p>
                    <ol class="steps steps-vertical">
                        <li class="step step-primary">申請内容を入力</li>
                        <li class="step">宛先と文面を確認</li>
                        <li class="step">Gmailで送信</li>
                    </ol>
                    <button class="btn w-full" type="button" data-dialog="apply-certificate">証明書を申請</button>
                    <ui:panel id="apply-certificate" title="証明書申請" show="${not empty certificateError or param.mode=='edit'}">
                        <div hx-push-url="false"><%@ include file="certificate.jspf" %></div>
                    </ui:panel>
                </div>
            </c:if>
        </div>
  </c:otherwise>
</c:choose>
</div>
</div>
