(() => {
    "use strict";
    const motion = matchMedia("(prefers-reduced-motion: no-preference)");
    const normalize = value => value.normalize("NFKC").toLowerCase().replace(/\s/g, "")
        .replace(/[ァ-ヶ]/g, ch => String.fromCharCode(ch.charCodeAt(0) - 96));

    function enter(element, from) {
        if (element && window.gsap && motion.matches) {
            gsap.from(element, { ...from, duration: .24, ease: "power2.out", clearProps: "transform,opacity" });
        }
    }

    function openPanel(dialog) {
        if (!dialog || dialog.open) return;
        dialog.showModal();
        const box = dialog.querySelector(".modal-box");
        box.scrollTop = 0;
        const position = dialog.querySelector("[data-order-picker] input:checked");
        if (position) {
            describePosition(position);
            const strip = position.closest(".stages-scroll");
            strip.scrollLeft += position.getBoundingClientRect().left - strip.getBoundingClientRect().left - strip.clientWidth / 2;
        }
        enter(box, { y: 12, opacity: .75 });
    }

    function describePosition(input) {
        const picker = input.closest("[data-order-picker]");
        const options = [...picker.querySelectorAll("input")];
        const index = options.indexOf(input);
        picker.querySelector("output").textContent = "選択した位置　" + (index+1) + " / " + options.length
            + "　" + input.closest("label").textContent.trim();
    }

    function selectStep(form) {
        const option = form.elements.selection.selectedOptions[0];
        const item = option?.dataset ?? {};
        form.elements.version.value = item.version || "";
        form.elements.from.value = item.from || "";
        form.elements.until.value = item.until || "";
        form.querySelector("[data-current-booking]").textContent = item.original?.trim()
            ? "変更前の予約　" + item.original : "";
        form.elements.confirm.checked = false;
        form.querySelector("[data-fit-selection]").hidden = !(item.from || item.until);
    }

    function filterChoices(form) {
        const selection = form.elements.selection;
        const query = normalize(form.querySelector("[data-filter-choices]")?.value || "");
        let count = 0;
        for (const option of selection.options) {
            if (!option.value) continue;
            option.hidden = option.disabled = !normalize(option.textContent).includes(query);
            if (!option.hidden) count++;
        }
        form.querySelector("[data-no-choices]").hidden = count !== 0;
        if (selection.selectedOptions[0]?.disabled) {
            selection.value = "";
            selectStep(form);
        }
    }

    function book(button) {
        const panel = document.getElementById("booking-dialog");
        const form = panel.querySelector("[data-booking-form]");
        const { day, room, start, end, min, max, rebook } = button.dataset;
        button.closest("dialog")?.close();
        form.reset();
        filterChoices(form);
        form.querySelector("[data-rebook-fields]").hidden = !rebook;
        form.querySelector("[data-slot-summary]").textContent = rebook
            ? "利用日・教室・時間を変更" : [day, room, "空き " + min + " 〜 " + max].join("　");
        const fields = form.elements;
        fields.day.value = day;
        if (rebook) {
            fields.selection.value = rebook;
            fields.room.value = Array.from(fields.room.options).find(o => o.textContent === room)?.value || "";
        }
        for (const input of [fields.start, fields.end]) {
            input.min = rebook ? "" : min;
            input.max = rebook ? "" : max;
        }
        fields.start.value = start;
        fields.end.value = end;
        selectStep(form);
        openPanel(panel);
    }

    function companyMode(form) {
        const company = form.querySelector("[name=company]:checked");
        const fields = form.querySelector("[data-new-company]");
        fields.hidden = fields.disabled = company?.value !== "0";
        if (!fields.hidden && !form.elements.namedItem("name").value) {
            form.elements.namedItem("name").value = form.querySelector("[data-filter-companies]").value.trim();
        }
        const picker = form.querySelector("[data-office-picker]");
        picker.disabled = picker.hidden = !company;
        const key = company?.value || "";
        if (picker.dataset.companyId === key) return;
        picker.dataset.companyId = key;
        const offices = form.elements.office;
        const add = offices.querySelector("[data-add-office]");
        offices.replaceChildren(offices.options[0], add);
        const choices = company?.closest("[data-company]")?.querySelector("template");
        if (choices) add.before(choices.content.cloneNode(true));
        offices.selectedIndex = 0;
        const branch = picker.querySelector("[data-office-fields]");
        branch.disabled = branch.hidden = true;
        branch.querySelectorAll("input").forEach(input => { input.value = ""; });
    }

    function filterCompanies(input) {
        const form = input.form;
        const search = normalize(input.value);
        let count = 0;
        form.querySelectorAll("[data-company]").forEach(label => {
            label.hidden = !normalize(label.textContent).includes(search);
            if (!label.hidden) count++;
            else label.querySelector("input").checked = false;
        });
        form.querySelector("[data-no-company]").hidden = count !== 0;
        companyMode(form);
    }

    function filterExams(group) {
        const search = normalize(group.querySelector("[data-exam-name]").value);
        const result = group.querySelector("select[data-exam-result], [data-exam-result]:checked")?.value || "";
        let count = 0;
        group.querySelectorAll("[data-exam]").forEach(item => {
            item.hidden = Boolean(result && result !== item.dataset.exam) || !normalize(item.dataset.name).includes(search);
            if (!item.hidden) count++;
        });
        const total = group.querySelector("[data-exam-count]");
        if (total) {
            total.textContent = count;
            group.querySelector("[data-exam-empty]").hidden = count !== 0;
            group.dispatchEvent(new CustomEvent("qualifications:filter"));
        } else {
            group.querySelector("[data-exam-total]").textContent = count + " 件・新しい順";
        }
    }

    document.addEventListener("click", ({target}) => {
        const reset = target.closest("[data-exam-reset]");
        if (!reset) return;
        const group = reset.closest("[data-exams]");
        const name = group.querySelector("[data-exam-name]");
        name.value = "";
        group.querySelector('[data-exam-result][value=""]').checked = true;
        filterExams(group);
        name.focus();
    });

    document.addEventListener("input", ({ target }) => {
        if (target.matches("[data-filter-companies]")) filterCompanies(target);
        if (target.matches("[data-filter-choices]")) filterChoices(target.form);
        if (target.matches("[data-booking-form] input:not([name=confirm]), [data-booking-form] select")) {
            target.form.elements.confirm.checked = false;
        }
        if (target.matches("[data-exam-name],[data-exam-result]")) filterExams(target.closest("[data-exams]"));
    });
    document.addEventListener("change", ({ target }) => {
        if (target.matches("[data-new-application] [name=company]")) companyMode(target.form);
        if (target.matches("[data-new-application] [name=office]")) {
            const fields = target.form.querySelector("[data-office-fields]");
            fields.hidden = fields.disabled = !target.selectedOptions[0].hasAttribute("data-add-office");
        }
        if (target.matches("[data-stage-result]")) {
            const close = target.form.elements.namedItem("close");
            close.disabled = close.parentElement.hidden = target.value !== "FAILED";
            if (close.disabled) close.checked = false;
        }
        if (target.matches("#booking-selection")) selectStep(target.form);
        if (target.matches("[data-order-picker] input")) describePosition(target);
    });
    document.addEventListener("click", e => {
        const fit = e.target.closest("[data-fit-selection]");
        if (fit) {
            const fields = fit.form.elements;
            if (fields.day.value && fields.start.value && fields.end.value) {
                fields.from.value = fields.day.value + "T" + fields.start.value;
                fields.until.value = fields.day.value + "T" + fields.end.value;
                fields.confirm.checked = false;
                enter(fields.from.parentElement.parentElement, { opacity: .6 });
            } else fit.form.reportValidity();
            return;
        }
        const button = e.target.closest("[data-dialog],[data-rebook],[data-student-card]");
        if (!button) return;
        if (button.matches("[data-student-card]")) {
            const reverse = button.getAttribute("aria-pressed") !== "true";
            button.setAttribute("aria-pressed", String(reverse));
            button.setAttribute("aria-describedby", reverse ? "id-back" : "id-front");
            button.querySelector("#id-front").setAttribute("aria-hidden", String(reverse));
            button.querySelector("#id-back").setAttribute("aria-hidden", String(!reverse));
        } else if (button.dataset.dialog === "booking-dialog" || button.dataset.rebook) {
            book(button);
        } else openPanel(document.getElementById(button.dataset.dialog));
    });

    // 後から選ばれた日付を優先し、遅れて届いた応答による表示・履歴の巻き戻しを防ぐ。
    let scheduleRequest;
    function clearScheduleRequest() {
        if (!scheduleRequest) return;
        scheduleRequest.target.removeAttribute("aria-busy");
        scheduleRequest = null;
    }

    document.addEventListener("htmx:beforeRequest", ({ detail: { target, elt, xhr } }) => {
        if (target?.id === "dashboard-page") clearScheduleRequest();
        if (target?.id !== "student-schedule" && target?.id !== "schedule-detail") return;
        clearScheduleRequest();
        target.setAttribute("aria-busy", "true");
        scheduleRequest = { xhr, target };
        // 同一フォームの次の送信は HTMX のキューに入る。先の応答で入力を消さない。
        const date = elt.querySelector("#schedule-date");
        const requested = date?.value;
        // 差し替えで DOM から外れたリクエスト元でも判定できるよう、要素に直接登録する。
        const check = event => {
            if (xhr !== scheduleRequest?.xhr || !target.isConnected || date?.value !== requested) event.preventDefault();
        };
        elt.addEventListener("htmx:beforeOnLoad", check);
        xhr.addEventListener("loadend", () => {
            elt.removeEventListener("htmx:beforeOnLoad", check);
            if (xhr === scheduleRequest?.xhr) clearScheduleRequest();
        }, { once: true });
        if (target.id === "student-schedule") {
            target.querySelector("[data-schedule-error]").textContent = "";
        } else {
            target.textContent = window.dashboardI18n.translate("予定を読み込んでいます…");
            openPanel(target.closest("dialog"));
        }
    });

    function finishScheduleRequest({ type, detail: { target, failed, xhr } }) {
        if (!scheduleRequest || xhr !== scheduleRequest.xhr) return;
        if (!failed && type === "htmx:afterRequest") return;
        if (target.id === "schedule-detail") {
            target.textContent = window.dashboardI18n.translate("予定を読み込めませんでした。閉じてもう一度日付を選んでください。");
        } else {
            const date = target.querySelector("#schedule-date");
            if (date) {
                date.value = date.defaultValue;
                date.dispatchEvent(new Event("input"));
            }
            target.querySelector("[data-schedule-error]").textContent =
                window.dashboardI18n.translate("時間割を更新できませんでした。もう一度お試しください。");
        }
    }
    for (const event of ["htmx:afterRequest", "htmx:sendError", "htmx:timeout"]) {
        document.addEventListener(event, finishScheduleRequest);
    }

    const ready = new WeakSet();
    function init() {
        const page = document.getElementById("dashboard-page");
        if (!page || ready.has(page)) return;
        ready.add(page);
        const exams = page.querySelector(".cert-browser[data-exams]");
        if (exams) filterExams(exams);
        enter(page.querySelector("[data-schedule-view]"), { opacity: .54 });
        openPanel(page.querySelector("dialog[data-open-on-load]"));
    }
    document.addEventListener("htmx:afterSettle", init);
    document.addEventListener("htmx:historyRestore", () => init());
    init();
})();
