(() => {
    "use strict";
    // HTMX で本文を交換しても区分選択だけを変更し、保存はフォーム送信まで行わない。
    document.addEventListener("click", event => {
        const button = event.target.closest("[data-cycle-attendance]");
        if (!button) return;
        const select = button.closest("[data-attendance-pupil]").querySelector("select");
        select.selectedIndex = select.selectedIndex % (select.options.length - 1) + 1;
        select.dispatchEvent(new Event("change", { bubbles: true }));
    });
    document.addEventListener("change", event => {
        if (!event.target.matches("[data-attendance-pupil] select")) return;
        const select = event.target;
        const source = select.closest("[data-attendance-pupil]").querySelector("[data-attendance-source]");
        source.textContent = select.value ? select.selectedOptions[0].textContent + "（未保存）" : "未登録";
        if (select.dataset.origin) {
            for (const target of select.form.querySelectorAll("[data-inherits]")) {
                if (target.dataset.inherits === select.dataset.origin) {
                    target.textContent = select.selectedOptions[0].textContent;
                }
            }
        }
    });
})();
