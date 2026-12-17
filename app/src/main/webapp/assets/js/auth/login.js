"use strict";

// deferで読み込むため、HTMLが読み込まれた後に実行されます。
(function () {
    const button = document.getElementById("open-forgot-password-modal");
    const dialog = document.getElementById("forgot-password-modal");

    if (button !== null && dialog !== null) {
        button.addEventListener("click", function () {
            if (!dialog.open) {
                dialog.showModal();
            }
        });

        dialog.addEventListener("close", function () {
            button.focus({ preventScroll: true });
        });
    }
})();

(function () {
    const toggleButton = document.getElementById("toggle-password-visibility");

    if (toggleButton === null) {
        return;
    }

    const targetId = toggleButton.dataset.target || "password";
    const passwordInput = document.getElementById(targetId);

    if (passwordInput === null) {
        return;
    }

    function showPassword(nextVisible) {
        passwordInput.type = nextVisible ? "text" : "password";
        const label = nextVisible ? "パスワードを隠す" : "パスワードを表示する";
        toggleButton.setAttribute("aria-label", window.dashboardI18n?.translate(label) ?? label);
    }

    window.addEventListener("campus:languagechange", () => showPassword(passwordInput.type === "text"));

    // 入力を表示したまま送信・履歴移動しても、平文のまま残さない。
    passwordInput.form.addEventListener("submit", () => showPassword(false));
    window.addEventListener("pagehide", function () {
        showPassword(false);
        passwordInput.value = "";
    });

    toggleButton.addEventListener("click", function (event) {
        const { selectionStart, selectionEnd, selectionDirection } = passwordInput;
        showPassword(passwordInput.type !== "text");
        // キーボード操作ではボタンにとどまり、次のTabで送信へ進める。
        if (event.detail > 0) {
            passwordInput.focus({ preventScroll: true });
        }
        passwordInput.setSelectionRange(selectionStart, selectionEnd, selectionDirection);
    });
})();

(function () {
    const form = document.getElementById("login-form");
    const submitButton = document.getElementById("login-submit-btn");
    const spinner = document.getElementById("login-submit-spinner");
    const submitText = document.getElementById("login-submit-text");

    if (form === null || submitButton === null) {
        return;
    }

    let isSubmitting = false;

    function setSubmitting(submitting) {
        isSubmitting = submitting;
        submitButton.disabled = submitting;
        submitButton.setAttribute("aria-busy", String(submitting));

        if (spinner !== null) {
            spinner.classList.toggle("hidden", !submitting);
        }
        if (submitText !== null) {
            const label = submitting ? "ログイン中..." : "ログイン";
            submitText.textContent = window.dashboardI18n?.translate(label) ?? label;
        }
    }

    form.addEventListener("submit", function (event) {
        if (isSubmitting) {
            event.preventDefault();
            return;
        }

        if (!form.checkValidity()) {
            return;
        }

        setSubmitting(true);
    });

    window.addEventListener("pageshow", function () {
        setSubmitting(false);
    });
})();
