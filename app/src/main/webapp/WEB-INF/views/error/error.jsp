<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${errorStatus == 404 ? 'ページが見つかりません' : '処理を完了できませんでした'}" scope="request" />
<%@ include file="../shared/head.jspf" %>
<main class="mx-auto flex min-h-[80svh] max-w-lg items-center px-4 py-8 sm:px-6" aria-labelledby="error-heading">
    <section class="card min-w-0 w-full border border-base-300 bg-base-100">
        <div class="card-body gap-3 p-5 sm:p-8">
            <div class="flex items-center justify-between gap-3">
                <h1 id="error-heading" class="text-xl leading-snug font-bold text-balance sm:text-2xl"><c:out value="${pageTitle}" /></h1>
                <%@ include file="../shared/language.jspf" %>
            </div>
            <p class="text-base leading-relaxed wrap-anywhere" role="alert"><c:out value="${errorMessage}" default="時間をおいて再度お試しください。" /></p>
            <div class="card-actions mt-3 items-center justify-between gap-4 border-t border-base-300 pt-5">
                <a class="btn btn-primary min-h-11 w-full focus-visible:outline-offset-4 sm:w-auto" href="<c:url value='/app/auth/login' />">${empty sessionScope.loginUser ? 'ログイン画面へ' : 'ホームへ戻る'}</a>
                <span class="text-sm font-medium text-base-content/75 tabular-nums wrap-anywhere"><c:out value="${errorStatus}" default="ERROR" /></span>
            </div>
        </div>
    </section>
</main>
<%@ include file="../shared/footer.jspf" %>
