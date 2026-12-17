<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="currentTab" value="curriculum" />
<c:url var="settingsUrl" value="/app/settings/index" />
<div class="settings-page workspace-stack" hx-history="false">
    <%@ include file="tabs.jspf" %>
    <%@ include file="curriculum-tabs.jspf" %>
    <c:choose>
        <c:when test="${empty setupTerms}">
            <section class="workspace-panel space-y-4">
                <p>設定未完了です。学期が登録されていません。</p>
                <a class="btn" href="${setupUrl}">年度セットアップ</a>
            </section>
        </c:when>
        <c:when test="${not empty enrollment}">
            <jsp:include page="/WEB-INF/views/academic/enrollment.jsp" />
        </c:when>
        <c:otherwise>
            <section class="workspace-panel space-y-4">
                <header class="workspace-head">
                    <h2><span>${setupYear}年度</span>　<span>${selectedTerm.number==1?'前期':'後期'}</span></h2>
                    <form method="get" action="${enrollmentUrl}" class="flex flex-wrap items-end gap-2">
                        <label class="grid gap-1 text-sm font-semibold">学校年度（西暦）
                            <select name="year" class="select">
                                <c:forEach var="year" items="${setupYears}">
                                    <option value="${year}" ${setupYear==year?'selected':''}>${year}</option>
                                </c:forEach>
                            </select>
                        </label>
                        <input type="hidden" name="q" value="<c:out value='${search.query}'/>">
                        <button class="btn">年度を変更</button>
                    </form>
                </header>
                <form method="get" action="${enrollmentUrl}" class="flex flex-wrap items-end gap-3">
                    <input type="hidden" name="year" value="${setupYear}">
                    <label class="grid gap-1 text-sm font-semibold">学期
                        <select class="select" name="term" required>
                            <c:forEach var="item" items="${setupTerms}">
                                <option value="${item.id}" ${selectedTerm.id==item.id?'selected':''}>${item.number==1?'前期':'後期'}</option>
                            </c:forEach>
                        </select>
                    </label>
                    <label class="grid grow basis-60 gap-1 text-sm font-semibold">学籍番号・氏名・ふりがな・クラス
                        <input type="search" class="input w-full" name="q" maxlength="201" value="<c:out value='${search.query}'/>">
                    </label>
                    <button class="btn btn-primary">検索</button>
                    <a class="btn" href="${enrollmentUrl}?year=${setupYear}&amp;term=${selectedTerm.id}">解除</a>
                </form>
                <p class="quiet">選択した学期の所属・履修を登録する生徒を選んでください。</p>
                <c:set var="states" value="${{'ENROLLED':'在籍','LEAVE':'休学','WITHDRAWN':'退学','GRADUATED':'卒業','UNASSIGNED':'所属未登録','UPCOMING':'履修開始前'}}" />
                <form method="get" action="${enrollmentUrl}">
                    <input type="hidden" name="year" value="${setupYear}">
                    <input type="hidden" name="term" value="${selectedTerm.id}">
                    <input type="hidden" name="q" value="<c:out value='${search.query}'/>">
                    <input type="hidden" name="page" value="${search.page}">
                    <ul class="divide-y divide-base-300 border-y border-base-300">
                        <c:forEach items="${directory.students}" var="row">
                            <li class="grid grid-cols-2 items-center gap-2 py-3 md:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_auto_auto] md:gap-5">
                                <div data-no-translate>
                                    <bdi class="block text-xs tabular-nums"><c:out value="${row.number}"/></bdi>
                                    <strong id="candidate-${row.id}"><c:out value="${row.name}"/></strong>
                                </div>
                                <span data-no-translate class="text-sm"><c:out value="${row.className}"/>　<c:out value="${row.course}"/></span>
                                <span class="text-sm">${states[row.status]}</span>
                                <button class="btn" name="student" value="${row.id}" aria-describedby="candidate-${row.id}">所属・履修</button>
                            </li>
                        </c:forEach>
                    </ul>
                </form>
                <c:if test="${empty directory.students}">
                    <p role="status">該当する項目がありません。検索条件を変更してください。</p>
                    <a class="btn" href="${studentCsvUrl}">生徒のCSV一括登録</a>
                </c:if>
                <c:if test="${search.page>1 or directory.more}">
                    <form method="get" action="${enrollmentUrl}" class="flex flex-wrap items-center justify-center gap-3">
                        <input type="hidden" name="year" value="${setupYear}">
                        <input type="hidden" name="term" value="${selectedTerm.id}">
                        <input type="hidden" name="q" value="<c:out value='${search.query}'/>">
                        <button class="btn" name="page" value="${search.page-1}" ${search.page==1?'disabled':''}>前へ</button>
                        <span aria-current="page">${search.page}</span>
                        <button class="btn" name="page" value="${search.page+1}" ${directory.more and search.page<10000?'':'disabled'}>次へ</button>
                    </form>
                </c:if>
            </section>
        </c:otherwise>
    </c:choose>
</div>
