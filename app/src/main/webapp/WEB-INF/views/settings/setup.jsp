<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="currentTab" value="setup" />
<c:url var="settingsUrl" value="/app/settings/index" />
<div class="settings-page workspace-stack">
<%@ include file="tabs.jspf" %>
<section class="workspace-panel">
<c:choose>
    <c:when test="${not empty progress}">
        <%@ include file="setup-progress.jspf" %>
    </c:when>
    <c:otherwise>
        <c:set var="ref" value="${setup.reference}" />
        <c:set var="school" value="${ref.school}" />
        <header class="workspace-head">
            <h2 class="max-md:sr-only">年度セットアップ</h2>
            <c:if test="${ref.latestYear > 0}">
                <a class="btn" href="${setupUrl}?year=${ref.latestYear}"><span>${ref.latestYear}年度</span><span>設定状況</span></a>
            </c:if>
        </header>
        <c:if test="${not empty setupError}">
            <p class="alert alert-error alert-soft mt-4" role="alert" tabindex="-1" autofocus><c:out value="${setupError}" /></p>
        </c:if>
        <p class="quiet mt-2">新年度の設定をまとめて登録します。各項目は上のタブから個別に登録できます。</p>
        <form action="${setupUrl}" method="post" class="setup-form" data-setup data-settings-times>
            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
            <input type="hidden" name="createToken" value="${createToken}">
            <input type="hidden" name="revision" value="${setup.revision}">
            <ol class="steps w-full" data-setup-steps>
                <li class="step">学校・年度</li>
                <li class="step">担任・課程</li>
                <li class="step">時限・教室</li>
                <li class="step">確認</li>
            </ol>
            <section data-step>
                <h3 tabindex="-1">学校情報</h3>
                <p class="quiet">校名と開校時間の変更は、登録時から全年度に反映されます。</p>
                <div class="setup-fields">
                    <label>学校名<input class="input w-full" name="name" maxlength="150" required value="<c:out value='${school.name}'/>"></label>
                    <label>開校時刻<input class="input w-full" type="time" step="1" name="opens" required value="${empty school?'08:00':school.opens}"></label>
                    <c:set var="closing" value="${empty school?'18:00':school.closes}" />
                    <label>閉校時刻
                        <span class="settings-end">
                            <input class="input w-full" name="closes" type="time" step="1" ${closing=='24:00:00' || closing=='24:00' ? 'disabled' : 'required'} value="${closing=='24:00:00' || closing=='24:00' ? '' : closing}">
                            <button type="button" class="btn" data-end-time aria-pressed="${closing=='24:00:00' || closing=='24:00'}" dir="ltr">24:00</button>
                            <input type="hidden" name="closes" value="24:00" ${closing=='24:00:00' || closing=='24:00' ? '' : 'disabled'}>
                        </span>
                    </label>
                </div>
                <div class="setup-heading">
                    <h3>年度と学期</h3>
                    <c:if test="${not empty ref.dates}">
                        <p class="quiet"><span>参照元</span> <span>${ref.dates.year}年度</span></p>
                    </c:if>
                </div>
                <div class="setup-fields setup-dates">
                    <label>学校年度（西暦）
                        <select class="select w-full" name="year" required>
                            <c:forEach var="year" items="${setup.years}"><option value="${year}">${year}</option></c:forEach>
                        </select>
                    </label>
                    <c:forEach var="field" items="${[['first','前期開始日'],['mid','前期終了日'],['next','後期開始日'],['last','後期終了日']]}">
                        <label>${field[1]}
                            <input type="date" class="input w-full" name="${field[0]}" aria-label="${field[1]}" required value="${setup.dates[field[0]]}">
                        </label>
                    </c:forEach>
                </div>
            </section>
            <%@ include file="setup-groups.jspf" %>
            <%@ include file="setup-facilities.jspf" %>
            <section data-step>
                <h3 tabindex="-1">年度設定の確認</h3>
                <dl class="setup-review" data-review></dl>
                <p class="quiet">年度と前後期、年間カレンダーを作成します。生徒の所属・履修、座席、週時間割は別途設定してください。</p>
                <label class="setup-choice">
                    <input type="checkbox" name="confirmed" value="yes" class="checkbox checkbox-primary" required>
                    登録内容を確認しました。
                </label>
            </section>
            <footer>
                <button type="button" class="btn" data-back hidden>戻る</button>
                <button type="button" class="btn btn-primary ms-auto" data-next hidden>次へ</button>
                <button class="btn btn-primary ms-auto" type="submit">一括登録する</button>
            </footer>
        </form>
    </c:otherwise>
</c:choose>
</section>
</div>
