(() => {
    "use strict";
    const form = document.getElementById("password-form");
    const dialog = form.closest("dialog");
    const status = form.querySelector('[role="status"]');
    const save = form.querySelector('[type="submit"]');
    const toggles = form.querySelectorAll("[aria-controls]");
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
            ? "新しいパスワードと確認用のパスワードが一致しません。" : "");
        if (target.form === form) status.textContent = "";
    });
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (save.disabled) return;
        save.disabled = true;
        status.className = "quiet";
        status.textContent = "変更しています…";
        try {
            const response = await fetch(form.action, { method: "POST", body: new URLSearchParams(new FormData(form)) });
            if (response.redirected) {
                location.assign(response.url);
                return;
            }
            const result = await response.json();
            if (response.ok) clear();
            status.className = response.ok ? "text-success" : "text-error";
            status.textContent = result.message;
        } catch {
            status.textContent = "変更結果を確認できません。通信状態とログイン状況を確認してください。";
        } finally {
            save.disabled = false;
            if (!dialog.open) clear();
        }
    });
})();
