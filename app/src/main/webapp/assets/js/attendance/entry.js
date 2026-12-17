(() => {
    "use strict";

    function showRoster(form, view) {
        form.dataset.view = view;
        for (const button of form.querySelectorAll("[data-roll-view]")) {
            button.setAttribute("aria-pressed", String(button.dataset.rollView === view));
        }
        for (const seats of form.querySelectorAll("[data-roll-seats]")) {
            seats.tabIndex = view === "seats" ? 0 : -1;
        }
        form.querySelector("[data-roll-views]").hidden = false;
    }

    // 区分の候補は保存値と区別して残す。元の値へ戻した場合は変更表示を解除する。
    function reflectMark(select, announce) {
        const pupil = select.closest("[data-attendance-pupil]");
        const changed = select.value !== select.dataset.original;
        const label = select.selectedOptions[0].textContent;
        select.dataset.kind = select.value || "UNCONFIRMED";
        pupil.querySelector("[data-attendance-source]").hidden = changed && !select.dataset.original;
        pupil.querySelector("[data-before]").hidden = !changed || !select.dataset.original;
        pupil.querySelector("[data-changed]").hidden = !changed;
        if (announce) pupil.querySelector("[data-spoken]").textContent = label;
        if (!select.dataset.origin) return;
        for (const target of select.form.querySelectorAll("[data-inherits]")) {
            if (target.dataset.inherits === select.dataset.origin) {
                target.textContent = label;
                target.dataset.kind = select.dataset.kind;
            }
        }
    }

    function updateTotals(form) {
        for (const lesson of form.querySelectorAll("[data-roll-lesson]")) {
            const totals = new Map();
            for (const mark of lesson.querySelectorAll("[data-attendance-pupil] [data-kind]")) {
                const kind = mark.dataset.kind;
                totals.set(kind, (totals.get(kind) || 0) + 1);
            }
            for (const count of lesson.querySelectorAll("[data-count]")) {
                const text = String(totals.get(count.dataset.count) || 0);
                if (count.textContent !== text) count.textContent = text;
            }
            lesson.querySelector(".roll-totals").hidden = false;
        }
        const missing = form.querySelector("[data-find-missing]");
        if (!missing) return;
        const remaining = form.querySelectorAll("select:invalid").length;
        missing.hidden = !remaining;
        missing.querySelector("[data-missing-count]").textContent = remaining;
        // 一括入力の引継ぎ表示は含めず、送信対象の欄だけを数える。
        const count = form.querySelectorAll("[data-changed]:not([hidden])").length;
        const unsaved = form.querySelector("[data-roll-unsaved]");
        unsaved.hidden = !count;
        unsaved.querySelector("strong").textContent = count;
    }

    function showNotice(form, view) {
        for (const button of form.querySelectorAll("[data-notice-view]")) {
            button.setAttribute("aria-pressed", String(button.dataset.noticeView === view));
        }
        // 非表示側の入力は切り替えても残すが、送信には含めない。
        for (const group of form.querySelectorAll("[data-notice-fields]")) {
            group.hidden = group.disabled = group.dataset.noticeFields !== view;
            const fields = [...group.querySelectorAll("select")];
            if (fields.length) fields[0].required = !fields.some(field => field.value);
        }
        form.querySelector("[value=notice]").disabled = !form.querySelector("select:enabled");
        form.querySelector("[data-notice-views]").hidden = false;
    }

    document.addEventListener("click", event => {
        const target = event.target;
        const view = target.closest("[data-roll-view]");
        if (view) return showRoster(view.form, view.dataset.rollView);
        const scope = target.closest("[data-notice-view]");
        if (scope) {
            const replace = scope.form.elements.namedItem("replace");
            if (replace) replace.checked = false;
            return showNotice(scope.form, scope.dataset.noticeView);
        }
        const missing = target.closest("[data-find-missing]");
        if (missing) {
            missing.form.querySelector("select:invalid")?.focus();
            return;
        }
        // 連絡内容の選択や座席表のスクロールで区分が変わらないよう、氏名だけで切り替える。
        const button = target.closest("[data-cycle-attendance]:enabled");
        const select = button?.closest("[data-attendance-pupil]").querySelector("select:enabled");
        if (!select) return;
        select.selectedIndex = select.selectedIndex % (select.options.length - 1) + 1;
        select.dispatchEvent(new Event("change", { bubbles: true }));
    });

    // 一覧では氏名にフォーカスを置いたまま上下に移動。選択欄の矢印操作には介入しない。
    document.addEventListener("keydown", event => {
        if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || event.isComposing) return;
        if (event.key !== "ArrowDown" && event.key !== "ArrowUp") return;
        const button = event.target.closest("[data-cycle-attendance]");
        if (button?.form?.dataset.view !== "list") return;
        const buttons = [...button.closest("[data-roll-lesson]").querySelectorAll("[data-cycle-attendance]:enabled")];
        const next = buttons[buttons.indexOf(button) + (event.key === "ArrowDown" ? 1 : -1)];
        if (!next) return;
        event.preventDefault();
        next.focus();
    });

    document.addEventListener("change", event => {
        const select = event.target;
        if (select.matches("[data-roll-notice] select")) {
            const replace = select.form.elements.namedItem("replace");
            if (replace) replace.checked = false;
            showNotice(select.form, select.closest("fieldset").dataset.noticeFields);
        }
        if (!select.matches("[data-attendance-pupil] select")) return;
        const overwrite = select.form.elements.namedItem("overwrite");
        if (overwrite) overwrite.checked = false;
        reflectMark(select, true);
        updateTotals(select.form);
    });

    function sync() {
        const form = document.querySelector("[data-roll-form]");
        if (form) {
            showRoster(form, form.dataset.view || (matchMedia("(width < 48rem)").matches ? "list" : "seats"));
            for (const select of form.querySelectorAll("[data-attendance-pupil] select")) reflectMark(select, false);
            updateTotals(form);
        }
        const notice = document.querySelector("[data-roll-notice]");
        if (notice) showNotice(notice, notice.querySelector("[data-notice-view][aria-pressed=true]").dataset.noticeView);
    }

    document.addEventListener("htmx:afterSwap", sync);
    document.addEventListener("htmx:historyRestore", sync);
    window.addEventListener("pageshow", sync);
    window.addEventListener("campus:languagechange", sync);
    sync();
})();
