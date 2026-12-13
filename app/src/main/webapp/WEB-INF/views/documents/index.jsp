<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="isOwner" value="${sessionScope.loginUser.accountType == 'STUDENT'}" />
<c:url var="documentList" value="/app/documents/index">
    <c:param name="student" value="${documents.studentId}" />
    <c:param name="tab" value="documents" />
</c:url>
<c:url var="certificatePost" value="/app/documents/certificate" />
<p class="mb-6 wrap-anywhere text-sm text-base-content/80" data-no-translate>
    <c:out value="${documents.profile.number}" />　<c:out value="${documents.profile.name}" />
    <c:if test="${not empty documents.affiliation}">
        <span class="mt-1 block">
            <c:out value="${documents.affiliation.department}" />　<c:out value="${documents.affiliation.course}" />　${documents.affiliation.grade}年
        </span>
    </c:if>
</p>
<c:choose>
    <c:when test="${not empty certificateMail}">
        <%@ include file="confirmation.jspf" %>
    </c:when>
    <c:when test="${not empty documents.resume}">
        <c:set var="draft" value="${empty submittedResume ? documents.resume : submittedResume}" />
        <%@ include file="resume.jspf" %>
    </c:when>
    <c:otherwise>
        <div class="grid gap-10 ${isOwner ? 'lg:grid-cols-2' : 'max-w-2xl'}">
            <section class="min-w-0" aria-labelledby="resume-list-title">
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
                                <li class="flex items-center justify-between gap-4 py-4">
                                    <div class="min-w-0 wrap-anywhere">
                                        <p class="font-semibold" data-no-translate><c:out value="${item.title}" /></p>
                                        <p class="mt-1 text-sm text-base-content/80">記載日　<c:out value="${item.writtenOn}" default="未入力" /></p>
                                    </div>
                                    <a href="<c:out value='${documentList}' />&amp;resume=${item.id}" class="btn shrink-0"
                                       aria-label="<c:out value='${item.title}' />を編集する">編集</a>
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </section>
            <c:if test="${isOwner}">
                <%@ include file="certificate.jspf" %>
            </c:if>
        </div>
    </c:otherwise>
</c:choose>
