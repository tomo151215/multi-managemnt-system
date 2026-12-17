(() => {
    "use strict";

    const translate = text => window.dashboardI18n?.translate(text) ?? text;
    const normalize = text => text.normalize("NFKC").toLowerCase().trim();

    function filterRecords(records) {
        const search = records.querySelector("[type=search]");
        const query = normalize(search.value);
        const incomplete = records.querySelector("[type=checkbox]")?.checked;
        let count = 0;
        for (const row of records.querySelectorAll("tbody tr")) {
            const matches = !query || [...row.cells].some(cell =>
                normalize(cell.lastElementChild.textContent).includes(query));
            row.hidden = !matches || (incomplete && row.dataset.incomplete !== "true");
            if (!row.hidden) count++;
        }
        records.querySelector("[data-settings-filter]").hidden = false;
        records.querySelector("[data-settings-empty]").hidden = count > 0;
        records.querySelector("[data-count]").textContent = count;
    }

    // 画面に読み込んだ対象と絞り込み欄の値が異なる場合は、そのまま保存しない。
    function pendingContext(page) {
        const notice = page.querySelector("[data-pending-context]");
        if (!notice) return;
        const pending = [...page.querySelectorAll("[data-setting-context]")].find(
            field => field.value !== field.dataset.settingContext);
        notice.hidden = !pending;
        return pending;
    }

    function yearDates(form) {
        const { year, first, mid, next, last } = form.elements;
        const validYear = year.validity.valid;
        const start = validYear ? year.valueAsNumber + "-04-01" : "";
        const end = validYear ? (year.valueAsNumber + 1) + "-03-31" : "";
        for (const field of [first, mid, next, last]) field.max = end;
        first.min = start;
        mid.min = first.value && first.validity.valid ? first.value : start;
        next.min = mid.value && mid.validity.valid
            ? new Date(mid.valueAsNumber + 86400000).toISOString().slice(0, 10) : start;
        last.min = next.value && next.validity.valid ? next.value : start;
    }

    function layout(form) {
        const { rows, cols, disabled: positions, scope, start } = form.elements;
        if (scope) {
            const selected = scope.selectedOptions[0]?.dataset;
            start.min = selected?.start > start.dataset.tomorrow ? selected.start : start.dataset.tomorrow;
            start.max = selected?.end || (Number(form.elements.year.value) + 1) + "-03-31";
        }
        const output = form.querySelector("[data-seat-preview]");
        const size = rows.valueAsNumber * cols.valueAsNumber;
        const seats = positions.value.trim().split(/[\s、,　]+/).filter(Boolean);
        const invalid = seats.length !== new Set(seats).size || seats.some(key => {
            const [r,c] = key.split("-").map(Number);
            return !/^[1-9][0-9]*-[1-9][0-9]*$/.test(key) || r > rows.valueAsNumber || c > cols.valueAsNumber;
        });
        const message = size > 400 ? translate("利用しない位置を含めて400マスまでです。")
            : invalid ? translate("利用しない位置の範囲と重複を確認してください。") : "";
        cols.setCustomValidity(size > 400 ? message : "");
        positions.setCustomValidity(invalid && size <= 400 ? message : "");
        output.hidden = !size || size < 1 || rows.validity.stepMismatch || cols.validity.stepMismatch;
        output.classList.toggle("settings-warning", !!message);
        output.textContent = message || translate("使用可能席") + " " + (size - seats.length) + " / " + size;
    }

    function checkSeats(form) {
        const seats = form.querySelectorAll("select");
        const counts = new Map();
        const warning = form.querySelector("[data-seat-duplicate]");
        if (!warning) return;
        for (const seat of seats) counts.set(seat.value, (counts.get(seat.value) ?? 0) + 1);
        warning.hidden = true;
        for (const seat of seats) {
            const duplicate = !!seat.value && counts.get(seat.value) > 1;
            seat.setCustomValidity(duplicate ? warning.textContent : "");
            seat.setAttribute("aria-invalid", String(duplicate));
            if (duplicate) warning.hidden = false;
        }
    }

    function update(form) {
        const fields = form.elements;
        if (form.hasAttribute("data-master-edit")) {
            const name = fields.namedItem("name");
            const choice = form.querySelector("select");
            const initial = choice?.querySelector("option[selected]") ?? choice?.options[0];
            const dirty = name.value !== name.defaultValue || (choice && choice.value !== initial?.value);
            form.closest("[data-master-row]").querySelector("[data-unsaved]").hidden = !dirty;
        }
        if (form.hasAttribute("data-school-year")) yearDates(form);
        if (form.hasAttribute("data-term-dates") && fields.start) fields.end.min = fields.start.value || fields.start.min;
        if (form.hasAttribute("data-settings-times")) {
            const start = fields.opens || fields.from;
            const end = form.querySelector("input[type=time][name=closes],input[type=time][name=until]");
            end.setCustomValidity("");
            if (!end.disabled && start.value && end.value && start.validity.valid && end.validity.valid &&
                    start.value.padEnd(8, ":00") >= end.value.padEnd(8, ":00")) {
                end.setCustomValidity(translate("終了時刻は開始時刻より後にしてください。"));
            }
        }
        if (form.hasAttribute("data-seat-layout")) layout(form);
        if (form.hasAttribute("data-seats")) checkSeats(form);
        if (form.hasAttribute("data-offering") && fields.confirmed) {
            const removing = fields.first.value === "OFF" && fields.second.value === "OFF";
            fields.confirmed.closest("label").hidden = !removing;
            fields.confirmed.required = removing;
            if (!removing) fields.confirmed.checked = false;
        }
        if (form.hasAttribute("data-certificate-contact")) {
            const choice = fields.staff;
            const [address, stopping, name] = form.querySelector("#contact-choice").children;
            address.hidden = !choice.value;
            stopping.hidden = !!choice.value;
            name.textContent = choice.value ? choice.selectedOptions[0].text : "";
        }
        if (form.hasAttribute("data-settings-reset")) {
            const error = form.querySelector("[data-reset-error]");
            const mismatch = !!fields.confirmation.value && fields.newPassword.value !== fields.confirmation.value;
            fields.confirmation.setCustomValidity(mismatch ? error.textContent : "");
            if (mismatch) {
                fields.confirmation.setAttribute("aria-invalid", "true");
                fields.confirmation.setAttribute("aria-describedby", error.id);
            } else {
                fields.confirmation.removeAttribute("aria-invalid");
                fields.confirmation.removeAttribute("aria-describedby");
            }
            error.hidden = !mismatch;
        }
    }

    function init() {
        const page = document.querySelector(".settings-page");
        if (!page) return;
        pendingContext(page);
        page.querySelectorAll("[data-settings-records]").forEach(filterRecords);
        page.querySelectorAll("form").forEach(update);
    }

    document.addEventListener("click", event => {
        const option = event.target.closest("[data-end-time]");
        if (!option) return;
        const time = option.previousElementSibling;
        const midnight = option.nextElementSibling;
        time.required = time.disabled;
        time.disabled = !time.disabled;
        midnight.disabled = !time.disabled;
        option.setAttribute("aria-pressed", String(time.disabled));
        update(time.form);
        if (!time.disabled) time.focus();
        option.dispatchEvent(new Event("input", { bubbles: true }));
    });
    document.addEventListener("keydown", event => {
        if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
        const tab = event.target.closest(".settings-tabs a");
        if (!tab) return;
        const rtl = document.documentElement.dir === "rtl";
        const target = { ArrowLeft: rtl ? tab.nextElementSibling : tab.previousElementSibling,
            ArrowRight: rtl ? tab.previousElementSibling : tab.nextElementSibling,
            Home: tab.parentElement.firstElementChild, End: tab.parentElement.lastElementChild }[event.key];
        if (target) {
            event.preventDefault();
            target.focus();
        }
    });
    document.addEventListener("input", event => {
        const page = event.target.closest(".settings-page");
        if (!page) return;
        const records = event.target.closest("[data-settings-records]");
        if (records) filterRecords(records);
        if (event.target.form) update(event.target.form);
        if (event.target.hasAttribute("data-setting-context")) pendingContext(page);
    });
    document.addEventListener("submit", event => {
        const page = event.target.closest(".settings-page");
        if (!page || event.target.method !== "post") return;
        const field = pendingContext(page);
        if (field) {
            event.preventDefault();
            field.focus();
        }
    });
    document.addEventListener("htmx:load", init);
    document.addEventListener("htmx:historyRestore", init);
    window.addEventListener("campus:languagechange", init);
    window.addEventListener("pageshow", init);
    init();
})();
