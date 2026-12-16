(() => {
    "use strict";
    const form = document.getElementById("password-form");
    const dialog = form.closest("dialog");
    const status = form.querySelector('[role="status"]');
    const toggles = form.querySelectorAll("[aria-controls]");
    const translate = label => window.dashboardI18n?.translate(label) ?? label;
    function show(button, visible) {
        const field = document.getElementById(button.getAttribute("aria-controls"));
        field.type = visible ? "text" : "password";
        button.setAttribute("aria-pressed", String(visible));
    }
    for (const button of toggles) {
        button.addEventListener("click", () => show(button, button.getAttribute("aria-pressed") !== "true"));
    }
    function clear() {
        form.reset();
        form.elements.newPassword.setCustomValidity("");
        form.elements.confirmation.setCustomValidity("");
        toggles.forEach(button => show(button, false));
        status.textContent = "";
    }
    dialog.addEventListener("close", () => {
        clear();
        document.querySelector(".account-menu-trigger")?.focus({ preventScroll: true });
    });
    // 再設定フォームも同じ書式と一致判定を利用する。
    document.addEventListener("input", ({ target }) => {
        if (!target.matches('input[autocomplete="new-password"]')) return;
        const { newPassword, confirmation } = target.form.elements;
        if (!newPassword || !confirmation) return;
        newPassword.setCustomValidity(newPassword.validity.patternMismatch ? newPassword.title : "");
        confirmation.setCustomValidity(confirmation.value && newPassword.value !== confirmation.value
            ? translate("新しいパスワードと確認用のパスワードが一致しません。") : "");
        if (target.form === form) status.textContent = "";
    });
    form.addEventListener("htmx:beforeRequest", () => {
        status.textContent = translate("変更しています…");
        form.setAttribute("aria-busy", "true");
        toggles.forEach(button => show(button, false));
    });
    form.addEventListener("htmx:beforeSwap", event => {
        const { xhr, target } = event.detail;
        if (target !== status) return;
        if (xhr.status === 422) {
            event.detail.shouldSwap = true;
            event.detail.isError = false;
        }
        if (xhr.status === 200 || !dialog.open) clear();
        if (!dialog.open) event.detail.shouldSwap = false;
    });
    form.addEventListener("htmx:afterRequest", event => {
        form.removeAttribute("aria-busy");
        if (event.detail.failed && dialog.open) {
            status.textContent = translate("変更結果を確認できません。通信状態とログイン状況を確認してください。");
        }
    });
})();
