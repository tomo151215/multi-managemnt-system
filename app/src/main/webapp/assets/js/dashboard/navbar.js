(() => {
    "use strict";

    // workspace.js の共通ハンドラーがパスワード変更を開く前に、親ダイアログを閉じる。
    // 閉じた後のフォーカス復帰は password.js に一本化する。
    document.addEventListener("click", event => {
        event.target.closest('#navbar-account [data-dialog="change-password"]')
            ?.closest("dialog").close();
    }, true);
})();
