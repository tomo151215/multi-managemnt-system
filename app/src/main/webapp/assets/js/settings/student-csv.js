(() => {
    "use strict";

    function showFilename(input) {
        const picker = input.closest(".csv-picker");
        const name = input.files[0]?.name ?? "";
        picker.querySelector("[data-csv-name]").textContent = name;
        picker.querySelector("[data-csv-empty]").hidden = Boolean(name);
        picker.querySelector("#csv-choose").hidden = false;
        picker.classList.add("is-ready");
    }

    function initPicker() {
        const input = document.querySelector(".csv-picker input[type=file]");
        if (input) showFilename(input);
    }
    document.addEventListener("change", ({target}) => {
        if (target.matches(".csv-picker input[type=file]")) showFilename(target);
    });
    document.addEventListener("htmx:load", initPicker);
    document.addEventListener("htmx:historyRestore", initPicker);
    initPicker();

    // 通常POSTを使用する。確認時は全員分のパスワードをハッシュ化するまで待つ。
    document.addEventListener("submit", event => {
        const form = event.target;
        if (!form.matches("form[data-csv-form]") || event.defaultPrevented) return;
        if (form.getAttribute("aria-busy") === "true") {
            event.preventDefault();
            return;
        }
        form.setAttribute("aria-busy", "true");
        form.querySelector("button[type=submit]").disabled = true;
        const busy = form.querySelector("[data-csv-busy]");
        if (busy) busy.hidden = false;
    });

    // 履歴から復帰しても、確認内容や初期パスワードを再表示しない。
    function clear(page) {
        if (!(page instanceof Element)) return;
        const root = page.matches("[data-student-csv]") ? page : page.querySelector("[data-student-csv]");
        if (!root) return;
        root.querySelectorAll("input").forEach(input => { input.value = ""; });
        root.replaceChildren();
    }

    document.addEventListener("htmx:beforeCleanupElement", event => clear(event.detail.elt));
    window.addEventListener("pagehide", () => clear(document.body));
    window.addEventListener("pageshow", event => {
        const root = document.querySelector("[data-student-csv]");
        if (event.persisted && root) window.location.replace(root.dataset.studentCsv);
    });
})();
