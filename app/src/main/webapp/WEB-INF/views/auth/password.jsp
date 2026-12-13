<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="dashboardUrl" value="${sessionScope.loginUser.accountType == 'STUDENT' ? '/app/dashboard/student' : '/app/dashboard/staff'}" />
<div class="max-w-lg">
    <p class="mb-6 wrap-anywhere text-sm text-base-content/80" translate="no">
        <c:out value="${sessionScope.loginUser.schoolEmail}" />
    </p>
    <c:choose>
        <c:when test="${passwordChanged}">
            <p role="status" class="alert alert-success alert-soft mb-6" tabindex="-1" autofocus>
                パスワードを変更しました。次回から新しいパスワードでログインしてください。
            </p>
            <a href="<c:out value='${dashboardUrl}' />" class="btn btn-primary">ダッシュボードへ戻る</a>
        </c:when>
        <c:otherwise>
            <c:if test="${not empty passwordError}">
                <p role="alert" class="alert alert-error alert-soft mb-6" tabindex="-1" autofocus>
                    <c:out value="${passwordError}" />
                </p>
            </c:if>
            <form method="post" action="<c:url value='/app/auth/password' />" class="space-y-6">
                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}' />">
                <input type="hidden" autocomplete="username" value="<c:out value='${sessionScope.loginUser.schoolEmail}' />">
                <div>
                    <label class="mb-2 block text-sm font-semibold" for="current-password">現在のパスワード</label>
                    <input id="current-password" name="currentPassword" type="password"
                           class="input h-12 w-full text-base" autocomplete="current-password" required>
                </div>
                <div class="border-t border-base-300 pt-6">
                    <label class="mb-2 block text-sm font-semibold" for="new-password">新しいパスワード</label>
                    <input id="new-password" name="newPassword" type="password" aria-describedby="password-rules"
                           class="input h-12 w-full text-base" autocomplete="new-password" minlength="12" required>
                    <p id="password-rules" class="mt-2 text-sm leading-6 text-base-content/80">
                        <c:out value="${passwordRequirements}" />
                    </p>
                </div>
                <div>
                    <label class="mb-2 block text-sm font-semibold" for="password-confirmation">新しいパスワード（確認）</label>
                    <input id="password-confirmation" name="confirmation" type="password"
                           class="input h-12 w-full text-base" autocomplete="new-password" minlength="12" required>
                </div>
                <div class="flex flex-col gap-2 sm:flex-row-reverse">
                    <button type="submit" class="btn btn-primary min-h-12">パスワードを変更する</button>
                    <a href="<c:out value='${dashboardUrl}' />" class="btn btn-ghost min-h-12">キャンセル</a>
                </div>
            </form>
        </c:otherwise>
    </c:choose>
</div>
