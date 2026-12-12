<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%--
    【実装場所：出席情報】
    本文をここへ実装します。URL /app/attendance/index とActionは維持できます。
    表示データはAction→Service→DAOで取得し、DTOとしてrequestへ渡します。
    JavaScriptのscriptタグや共通ヘッダは本文へ追加しません。
    POST機能を追加する場合は別のPostActionとCSRF検証が必要です。
--%>
<p class="leading-7 text-base-content/70">クラスや日付を選び、出欠状況を確認・登録します。</p>
