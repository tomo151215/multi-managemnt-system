<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="ログイン" scope="request" />
<%@ include file="../shared/head.jspf" %>

<main class="login-page">
    <section class="login-panel card" aria-labelledby="login-title">
        <figure class="login-poster" data-theme="light">
            <img src="<c:url value='/assets/images/login/miyazaki-campus-day.png' />"
                 width="1152" height="864" fetchpriority="high" alt="宮崎マルチメディア専門学校の校舎の水彩画">
        </figure>
        <div class="login-content">
            <div class="login-toolbar">
                <p class="brand-wordmark" data-animate="wordmark" dir="ltr" role="img" aria-label="PANOPTICON" translate="no">PANOPTICON</p>
                <%@ include file="../shared/language.jspf" %>
                <label class="login-theme" title="表示テーマを切り替える">
                    <ui:actionIcon name="sun" />
                    <input id="login-theme-toggle" type="checkbox" role="switch"
                           class="toggle toggle-primary" aria-label="ダークモード">
                    <ui:actionIcon name="moon" />
                </label>
            </div>
            <header>
                <h1 id="login-title" class="text-3xl font-bold tracking-tight">ログイン</h1>
                <p class="mt-2 text-sm text-base-content/80">宮崎マルチメディア専門学校</p>
            </header>
            <%@ include file="login-form.jspf" %>
        </div>
    </section>
    <%@ include file="password-help.jspf" %>
</main>
<script src="<c:url value='/assets/js/auth/login.js' />" defer></script>
<script src="<c:url value='/assets/js/auth/campus-art.js' />" defer></script>
<script src="<c:url value='/assets/vendor/gsap.min.js' />" defer></script>
<script src="<c:url value='/assets/js/dashboard/motion.js' />" defer></script>
<script src="<c:url value='/assets/js/common/wordmark.js' />" defer></script>
</body>
</html>
