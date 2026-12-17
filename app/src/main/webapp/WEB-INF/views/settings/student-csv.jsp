<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:url var="csvUrl" value="/app/settings/student-csv" />
<c:url var="settingsUrl" value="/app/settings/index" />
<c:set var="currentTab" value="student-csv" />
<c:set var="issued" value="${not empty csvIssued}" />
<div class="settings-page workspace-stack" hx-history="false" data-student-csv="${csvUrl}">
    <%@ include file="tabs.jspf" %>
    <section class="workspace-panel min-w-0 space-y-5" hx-boost="false" aria-labelledby="csv-heading">
        <ol class="steps w-full text-sm">
            <li class="step step-primary" aria-current="${empty csvRows ? 'step' : 'false'}">ファイル選択</li>
            <li class="step ${not empty csvRows ? 'step-primary' : ''}" aria-current="${not empty csvRows and not issued ? 'step' : 'false'}">登録内容の確認</li>
            <li class="step ${issued ? 'step-primary' : ''}" aria-current="${issued ? 'step' : 'false'}">初期パスワード</li>
        </ol>
        <c:choose>
            <c:when test="${not empty csvRows}">
                <div class="flex flex-wrap items-center gap-3">
                    <h2 id="csv-heading" class="text-xl font-bold">${issued ? 'アカウントを発行しました' : '登録内容の確認'}</h2>
                    <span class="badge badge-soft badge-primary tabular-nums"><span>件数</span> ${fn:length(csvRows)}</span>
                </div>
                <c:choose>
                    <c:when test="${issued}">
                        <p class="alert alert-warning alert-soft" role="status">初期パスワードの表示は今回限りです。紙に転記し、本人確認後に個別にお渡しください。</p>
                    </c:when>
                    <c:otherwise>
                        <p>まだ登録されていません。誤りがあればCSVを修正し、選び直してください。</p>
                    </c:otherwise>
                </c:choose>
                <div class="max-h-[50dvh] overflow-auto rounded-box border border-base-300" tabindex="0" role="region" aria-labelledby="csv-heading">
                    <table class="table table-sm table-pin-rows">
                        <thead>
                        <tr>
                            <th scope="col">行</th>
                            <th scope="col">学籍番号</th>
                            <th scope="col">氏名</th>
                            <th scope="col">学校配布メールアドレス</th>
                            <c:choose>
                                <c:when test="${issued}"><th scope="col">初期パスワード</th></c:when>
                                <c:otherwise>
                                    <c:forEach var="col" items="${csvColumns}" begin="6">
                                        <th scope="col"><c:out value="${col.label}" /></th>
                                    </c:forEach>
                                </c:otherwise>
                            </c:choose>
                        </tr>
                        </thead>
                        <tbody data-no-translate>
                        <c:forEach var="row" items="${csvRows}" varStatus="loop">
                            <tr>
                                <th scope="row" class="tabular-nums">${row.line}</th>
                                <td dir="ltr"><c:out value="${row.account.studentNumber}" /></td>
                                <td class="min-w-36 max-w-64 wrap-anywhere">
                                    <c:if test="${not issued}">
                                        <small class="block"><bdi><c:out value="${row.account.familyKana}" /></bdi> <bdi><c:out value="${row.account.givenKana}" /></bdi></small>
                                    </c:if>
                                    <bdi><c:out value="${row.account.familyName}" /></bdi> <bdi><c:out value="${row.account.givenName}" /></bdi>
                                </td>
                                <td dir="ltr" class="min-w-48 max-w-72 wrap-anywhere"><c:out value="${row.account.email}" /></td>
                                <c:choose>
                                    <c:when test="${issued}">
                                        <td dir="ltr" class="font-mono text-base select-all whitespace-nowrap"><c:out value="${csvIssued.passwordAt(loop.index)}" /></td>
                                    </c:when>
                                    <c:otherwise>
                                        <td dir="ltr" class="whitespace-nowrap"><c:out value="${row.birthDate}" default="—" /></td>
                                        <td dir="auto"><c:out value="${row.gender}" default="—" /></td>
                                        <td dir="ltr"><c:out value="${row.phone}" default="—" /></td>
                                        <td dir="ltr" class="min-w-40 max-w-72 wrap-anywhere"><c:out value="${row.contactEmail}" default="—" /></td>
                                        <td dir="ltr"><c:out value="${row.postalCode}" default="—" /></td>
                                        <td dir="auto" class="min-w-56 max-w-80 wrap-anywhere"><c:out value="${row.address}" default="—" /></td>
                                        <td dir="auto" class="min-w-56 max-w-80 wrap-anywhere"><c:out value="${row.addressKana}" default="—" /></td>
                                    </c:otherwise>
                                </c:choose>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
                <c:choose>
                    <c:when test="${issued}">
                        <a class="btn btn-primary" href="${settingsUrl}?tab=account">転記を終えて一覧に戻る</a>
                    </c:when>
                    <c:otherwise>
                        <form action="${csvUrl}" method="post" class="space-y-4" autocomplete="off" data-csv-form>
                            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}' />">
                            <input type="hidden" name="operation" value="register">
                            <input type="hidden" name="createToken" value="<c:out value='${createToken}' />">
                            <input type="hidden" name="payload" value="<c:out value='${csvPayload}' />">
                            <label class="flex cursor-pointer items-start gap-3">
                                <input type="checkbox" class="checkbox checkbox-primary" name="confirmed" value="yes" required>
                                <span>全員の情報を確認しました。次の画面で初期パスワードを控えます。</span>
                            </label>
                            <div class="flex flex-wrap items-center gap-3">
                                <button class="btn btn-primary" type="submit">全員を登録</button>
                                <a class="btn btn-ghost" href="${csvUrl}">ファイルを選び直す</a>
                                <p role="status" data-csv-busy hidden>登録中です。画面を閉じずにお待ちください。</p>
                            </div>
                        </form>
                    </c:otherwise>
                </c:choose>
            </c:when>
            <c:otherwise>
                <header class="flex flex-wrap items-center justify-between gap-3">
                    <div>
                        <h2 id="csv-heading" class="text-xl font-bold max-md:sr-only">生徒のCSV一括登録</h2>
                        <p class="mt-1 text-sm">新規生徒のみ。UTF-8、1〜100人、256 KiB以内。</p>
                    </div>
                    <a class="btn btn-outline" href="${csvUrl}?template=1" download="students.csv">CSVテンプレートを取得</a>
                </header>
                <c:if test="${not empty csvError}">
                    <p class="alert alert-error alert-soft" role="alert" tabindex="-1" autofocus><c:out value="${csvError}" /></p>
                </c:if>
                <c:if test="${not empty csvIssues}">
                    <p id="csv-errors" class="alert alert-error alert-soft" role="alert" tabindex="-1" autofocus>登録できませんでした。次の箇所を修正し、再度選択してください。</p>
                    <div class="max-h-64 overflow-auto" role="region" tabindex="0" aria-labelledby="csv-errors">
                        <table class="table table-sm table-pin-rows">
                            <thead><tr><th scope="col">行</th><th scope="col">列名</th><th scope="col">修正内容</th></tr></thead>
                            <tbody>
                            <c:forEach var="issue" items="${csvIssues}">
                                <tr>
                                    <th scope="row">${issue.line > 0 ? issue.line : '—'}</th>
                                    <td dir="ltr" data-no-translate class="font-mono"><c:out value="${empty issue.column ? '—' : issue.column}" /></td>
                                    <td><c:out value="${issue.message}" /></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:if>
                <form action="${csvUrl}" method="post" enctype="multipart/form-data" autocomplete="off" data-csv-form
                      class="flex flex-wrap items-end gap-3 border-b border-base-300 pb-5">
                    <label class="grid min-w-0 grow gap-2 text-sm font-medium">
                        <span id="csv-label">CSVファイル</span>
                        <span class="csv-picker">
                            <input class="file-input w-full min-w-0" type="file" name="csv" accept=".csv,text/csv"
                                   aria-labelledby="csv-label csv-choose" required>
                            <span class="btn btn-outline" id="csv-choose" hidden>ファイル選択</span>
                            <span data-csv-empty hidden>未選択</span>
                            <bdi class="min-w-0 wrap-anywhere" data-csv-name data-no-translate aria-live="polite"></bdi>
                        </span>
                    </label>
                    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}' />">
                    <input type="hidden" name="operation" value="check">
                    <button class="btn btn-primary" type="submit">内容を確認</button>
                </form>
                <div class="grid min-w-0 gap-6 lg:grid-cols-2">
                    <div class="min-w-0 space-y-3 text-sm leading-relaxed">
                        <h3 class="text-base font-semibold">入力方法</h3>
                        <ul class="list-disc space-y-2 ps-5">
                            <li>列名と順序を保ち、1行に1人ずつ入力します。任意の列は空欄にできます。</li>
                            <li>学籍番号と学校配布メールは半角で入力します。ファイル内と登録済みの重複は使えません。メールの大文字と小文字は区別しません。</li>
                            <li>生年月日は今日以前のYYYY-MM-DDで入力してください。</li>
                            <li>カンマを含む値は二重引用符で囲みます。セル内の改行は使えません。</li>
                            <li>制御文字と、先頭の = + - @ は使用できません。</li>
                        </ul>
                        <h3 class="pt-2 text-base font-semibold">記入例</h3>
                        <code dir="ltr" class="block rounded-box bg-base-200 p-3 text-start wrap-anywhere" data-no-translate><c:out value="${csvExample}" /></code>
                    </div>
                    <div class="min-w-0 overflow-x-auto">
                        <table class="table table-sm">
                            <thead><tr><th scope="col">列名</th><th scope="col">項目</th><th scope="col">必須</th><th scope="col">最大文字数</th></tr></thead>
                            <tbody>
                            <c:forEach var="field" items="${csvColumns}">
                                <tr>
                                    <th scope="row" data-no-translate class="font-mono" dir="ltr"><c:out value="${field.name}" /></th>
                                    <td><c:out value="${field.label}" /></td>
                                    <td>${field.required ? '必須' : '任意'}</td>
                                    <td class="tabular-nums">${field.limit}</td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</div>
