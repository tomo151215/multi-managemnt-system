(() => {
    "use strict";

    const translate = text => window.dashboardI18n?.translate(text) ?? text;

    // 日付を月日で引き継ぐ。2月末だけは移動先の年度に合わせる。
    function termDates(form, shift) {
        const { year, first, mid, next, last } = form.elements;
        const y = Number(year.value);
        const start = y + "-04-01";
        const end = (y + 1) + "-03-31";
        if (shift) {
            for (const input of [first, mid, next, last]) {
                const [, month, day] = input.value.split("-").map(Number);
                if (!month) continue;
                const year = month < 4 ? y + 1 : y;
                const limit = new Date(Date.UTC(year, month, 0)).getUTCDate();
                input.value = new Date(Date.UTC(year, month - 1, Math.min(day, limit))).toISOString().slice(0, 10);
                input.dispatchEvent(new Event("change"));
            }
        }
        for (const input of [first, mid, next, last]) input.max = end;
        first.min = start;
        mid.min = first.value || start;
        next.min = mid.value ? new Date(mid.valueAsNumber + 86400000).toISOString().slice(0, 10) : start;
        last.min = next.value || start;
    }

    function choices(form) {
        const fields = form.elements;
        for (const block of form.querySelectorAll("[data-choice]")) {
            const [checkbox, ...members] = block.querySelectorAll("input,select");
            for (const field of members) {
                field.disabled = !checkbox.checked;
                if (field.hasAttribute("data-needed")) field.required = true;
            }
        }
        if (fields.extra.checked) {
            fields.newCourse.disabled = fields.department.disabled = fields.course.value !== "0";
            fields.newDepartment.disabled = fields.department.disabled || fields.department.value !== "0";
            fields.newSubject.disabled = fields.subject.value !== "0";
            fields.requirement.disabled = fields.terms.disabled = fields.subject.value === "-1";
        }
        const names = new Set();
        for (const input of form.querySelectorAll("input[name=group],input[name^='group.']")) {
            const name = input.value.trim();
            input.setCustomValidity(name && names.has(name) ? translate("クラス名が重複しています。") : "");
            if (name && !input.disabled) names.add(name);
        }
        let end = "00:00";
        for (const period of form.querySelectorAll("input[name=period]:checked")) {
            const start = fields.namedItem("start." + period.value);
            const until = fields.namedItem("end." + period.value);
            start.setCustomValidity(start.value && start.value < end ? translate("時限が重複しています。") : "");
            until.setCustomValidity(until.value && start.value >= until.value ? translate("終了時刻は開始時刻より後にしてください。") : "");
            end = until.value;
        }
    }

    function review(form) {
        const output = form.querySelector("[data-review]");
        output.replaceChildren();
        function add(label, value) {
            const key = document.createElement("dt");
            key.dataset.noTranslate = "";
            key.textContent = translate(label);
            const detail = document.createElement("dd");
            detail.dataset.noTranslate = "";
            detail.textContent = value;
            output.append(key, detail);
        }
        const fields = form.elements;
        const value = key => fields.namedItem(key).value.trim();
        const selected = key => fields.namedItem(key).selectedOptions[0].textContent.trim();
        const closing = form.querySelector("[name=closes]:enabled").value;
        add("学校情報", value("name") + "　" + value("opens") + " – " + closing);
        add("学校年度（西暦）", value("year"));
        add("前期", value("first") + " – " + value("mid"));
        add("後期", value("next") + " – " + value("last"));
        for (const group of form.querySelectorAll("[name=groupId]:checked")) {
            add("年度クラスと担任", value("group." + group.value) + " / " + selected("teacher." + group.value));
            for (const checked of group.closest("[data-choice]").querySelectorAll(".setup-program input:checked")) {
                add("年度課程", checked.closest("label").textContent.trim().replace(/\s+/g, " "));
            }
        }
        if (fields.extra.checked) {
            add("年度クラスと担任", value("group") + " / " + selected("teacher"));
            const department = fields.department.value === "0" ? value("newDepartment") : selected("department");
            const course = fields.course.value === "0" ? department + " / " + value("newCourse") : selected("course");
            add("年度課程", course + " / " + translate("学年") + " " + value("grade"));
            add("開講科目", [translate("朝HR"), translate("通年"), translate("必修")].join(" / "));
            if (fields.subject.value !== "-1") {
                const subject = fields.subject.value === "0" ? value("newSubject") : selected("subject");
                add("開講科目", [subject, selected("terms"), selected("requirement")].join(" / "));
            }
        }
        for (const period of form.querySelectorAll("[name=period]:checked")) {
            const id = period.value;
            add("時限", value("period." + id) + "　" + value("start." + id) + " – " + value("end." + id));
        }
        if (value("room")) add("教室", value("room"));
    }

    function show(form, index, focus) {
        const sections = [...form.querySelectorAll("[data-step]")];
        const last = index === sections.length - 1;
        form.dataset.stepIndex = String(index);
        sections.forEach((section, i) => { section.hidden = i !== index; });
        form.querySelectorAll("[data-setup-steps] li").forEach((step, i) => {
            step.classList.toggle("step-primary", i <= index);
            if (i === index) step.setAttribute("aria-current", "step");
            else step.removeAttribute("aria-current");
        });
        form.querySelector("[data-back]").hidden = index === 0;
        form.querySelector("[data-next]").hidden = last;
        form.querySelector("[type=submit]").hidden = !last;
        if (last) review(form);
        if (focus) {
            sections[index].querySelector("h3").focus({ preventScroll: true });
            form.querySelector("[data-setup-steps]").scrollIntoView({ block: "start" });
        }
    }

    function validate(form, all) {
        const sections = [...form.querySelectorAll("[data-step]")];
        for (const [index, section] of sections.entries()) {
            if (!all && section.hidden) continue;
            const invalid = [...section.querySelectorAll("input,select")].find(
                field => field.form === form && field.willValidate && !field.validity.valid);
            if (invalid) {
                if (section.hidden) show(form, index, true);
                invalid.reportValidity();
                return false;
            }
        }
        return true;
    }

    document.addEventListener("input", event => {
        const form = event.target.closest("form[data-setup]");
        if (!form) return;
        if (event.target !== form.elements.confirmed) form.elements.confirmed.checked = false;
        if (event.target.type === "date" || event.target === form.elements.year) {
            termDates(form, event.target === form.elements.year);
        }
        choices(form);
    });

    document.addEventListener("click", event => {
        const control = event.target.closest("[data-setup] [data-next], [data-setup] [data-back]");
        if (!control) return;
        const form = control.form;
        const increment = control.hasAttribute("data-next") ? 1 : -1;
        if (increment > 0 && !validate(form, false)) return;
        show(form, Number(form.dataset.stepIndex) + increment, true);
    });

    document.addEventListener("submit", event => {
        const form = event.target;
        if (!form.matches("form[data-setup]")) return;
        const next = form.querySelector("[data-next]");
        if (!next.hidden) {
            event.preventDefault();
            next.click();
        } else if (!validate(form, true)) event.preventDefault();
    });

    function init() {
        const form = document.querySelector("form[data-setup]");
        if (!form) return;
        form.noValidate = true;
        termDates(form, false);
        choices(form);
        show(form, Number(form.dataset.stepIndex || 0), false);
    }
    document.addEventListener("htmx:load", init);
    document.addEventListener("htmx:historyRestore", init);
    window.addEventListener("campus:languagechange", init);
    window.addEventListener("pageshow", init);
    init();
})();
