(() => {
    "use strict";
    const motion = matchMedia("(prefers-reduced-motion: no-preference)");
    const finePointer = matchMedia("(hover: hover) and (pointer: fine)");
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

    function reserve(form) {
        const { reserve, room, venue, starts, ends } = form.elements;
        if (reserve.checked) venue.value = "SCHOOL";
        form.querySelector("[data-room-chooser]").hidden = !reserve.checked;
        room.disabled = !reserve.checked;
        room.required = starts.required = ends.required = reserve.checked;
    }

    function companyMode(form) {
        const fields = form.querySelector("[data-new-company]");
        fields.hidden = fields.disabled = form.elements.company.value !== "0";
        if (!fields.hidden && !form.elements.namedItem("name").value) {
            form.elements.namedItem("name").value = form.querySelector("[data-filter-companies]").value.trim();
        }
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
        const result = group.querySelector("[data-exam-result]").value;
        let count = 0;
        group.querySelectorAll("[data-exam]").forEach(item => {
            item.hidden = Boolean(result && result !== item.dataset.exam) || !normalize(item.dataset.name).includes(search);
            if (!item.hidden) count++;
        });
        group.querySelector("[data-exam-total]").textContent = count + " 件・新しい順";
    }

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
        if (target.matches("#booking-selection")) selectStep(target.form);
        if (target.matches("[data-order-picker] input")) describePosition(target);
        if (target.matches("[name=reserve]")) reserve(target.form);
        if (target.matches("[name=venue]") && target.form?.elements.reserve && target.value !== "SCHOOL") {
            target.form.elements.reserve.checked = false;
            reserve(target.form);
        }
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

    function setupCard(card) {
        if (!card || !window.gsap) return;
        card.addEventListener("pointermove", e => {
            if (!motion.matches || !finePointer.matches) return;
            const box = card.parentElement.getBoundingClientRect();
            gsap.to(card, { rotationY: ((e.clientX - box.left) / box.width - .5) * 12,
                rotationX: (.5 - (e.clientY - box.top) / box.height) * 12, duration: .22, overwrite: "auto" });
        });
        card.addEventListener("pointerleave", () => gsap.to(card, {
            rotationY: 0, rotationX: 0, duration: motion.matches ? .3 : 0, overwrite: "auto", clearProps: "transform"
        }));
    }

    document.addEventListener("htmx:beforeRequest", ({ detail }) => {
        if (detail.target?.id !== "schedule-detail") return;
        detail.target.textContent = "予定を読み込んでいます…";
        openPanel(detail.target.closest("dialog"));
    });
    document.addEventListener("htmx:afterRequest", ({ detail }) => {
        if (detail.target?.id === "schedule-detail" && detail.failed) {
            detail.target.textContent = "予定を読み込めませんでした。閉じてもう一度日付を選んでください。";
        }
    });

    const ready = new WeakSet();
    function init(source) {
        const page = document.getElementById("dashboard-page");
        if (!page || ready.has(page)) return;
        ready.add(page);
        setupCard(page.querySelector("[data-student-card]"));
        enter(page.querySelector(".home-digest"), { y: 8, opacity: .8 });
        enter(page.querySelector("[data-schedule-view]"), { x: source?.rel === "prev" ? -18 : 18, opacity: .72 });
        page.querySelectorAll("[name=reserve]").forEach(check => reserve(check.form));
        openPanel(page.querySelector("dialog[data-open-on-load]"));
    }
    document.addEventListener("htmx:afterSettle", event => init(event.detail.requestConfig?.elt));
    document.addEventListener("htmx:historyRestore", () => init());
    init();
})();
