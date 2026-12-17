(() => {
    "use strict";
    document.addEventListener("change", ({target}) => {
        if (target.id === "schedule-date" && target.validity.valid) target.form.requestSubmit();
    });

    // 学校の時刻（JST）で判定し、並行授業も含め開始・終了の境界でだけ更新する。
    let phaseTimer;
    function stopPhases() {
        clearTimeout(phaseTimer);
    }
    function updatePhases() {
        stopPhases();
        if (document.hidden) return;
        const now = Date.now();
        const slots = [...document.querySelectorAll(".schedule-page .lesson-phase")].map(label => ({
            label, start: Date.parse(label.dataset.start), end: Date.parse(label.dataset.end)
        }));
        let next = Infinity;
        let refresh = Infinity;
        for (const {start, end} of slots) {
            // JSP は当日分のみ出力する。端末の時計が大きく遅れていても長期タイマーを作らない。
            if (!(start < end) || end - now > 86_400_000) continue;
            if (start > now) next = Math.min(next, start);
            if (end > now) refresh = Math.min(refresh, end);
        }
        for (const {label, start, end} of slots) {
            if (start <= now && now < end) label.dataset.phase = "current";
            else if (start === next && start < end) label.dataset.phase = "next";
            else delete label.dataset.phase;
        }
        const boundary = Math.min(next, refresh);
        if (Number.isFinite(boundary)) phaseTimer = setTimeout(updatePhases, boundary - now);
    }
    document.addEventListener("visibilitychange", updatePhases);
    window.addEventListener("pagehide", stopPhases);
    window.addEventListener("pageshow", updatePhases);
    document.addEventListener("htmx:beforeCleanupElement", ({target}) => {
        if (target.matches(".schedule-page, #dashboard-page, #schedule-detail")) stopPhases();
    });

    // 初期表示だけ当日の列を時限軸の右に収める。日別詳細を閉じた後は横位置を保つ。
    const schedules = new WeakSet();
    function initSchedule(event) {
        const root = document.querySelector(".schedule-page");
        if (!root) return;
        updatePhases();
        if (schedules.has(root)) return;
        schedules.add(root);
        const current = root.querySelector(".schedule-surface [aria-current=date]");
        const scroll = current?.closest(".class-scroll");
        if (scroll && scroll.scrollWidth > scroll.clientWidth) {
            const axis = scroll.querySelector("th").offsetWidth;
            const center = current.getBoundingClientRect().left + current.offsetWidth / 2;
            scroll.scrollLeft += center - scroll.getBoundingClientRect().left - (scroll.clientWidth + axis) / 2;
        }
        // 年間の全日を順に Tab 移動せず、月ごとに一度だけ日付に入る。
        for (const month of root.querySelectorAll(".month-grid, .annual-month")) {
            const first = month.querySelector("[aria-current=date]") || month.querySelector("button");
            for (const day of month.querySelectorAll("button")) day.tabIndex = day === first ? 0 : -1;
            month.setAttribute("role", "group");
            month.setAttribute("aria-describedby", "schedule-key-help");
        }
        if (current?.matches("button") && event?.detail?.requestConfig?.elt?.id === "schedule-today") {
            current.focus({ preventScroll: true });
            current.scrollIntoView({ block: "center" });
        }
    }
    initSchedule();
    document.addEventListener("htmx:afterSettle", initSchedule);
    document.addEventListener("htmx:historyRestore", initSchedule);
    document.addEventListener("focusin", ({target}) => {
        if (!target.matches(".schedule-page :is(.month-grid, .annual-month) button")) return;
        const previous = target.parentElement.querySelector('[tabindex="0"]');
        if (previous) previous.tabIndex = -1;
        target.tabIndex = 0;
    });
    document.addEventListener("keydown", event => {
        const {target, key} = event;
        if (!(target instanceof Element) || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || event.defaultPrevented) return;
        if (target.closest(".schedule-page #lesson-dialog")) {
            if (key === "ArrowLeft") target.closest("dialog").querySelector("[data-lesson-prev]").click();
            else if (key === "ArrowRight") target.closest("dialog").querySelector("[data-lesson-next]").click();
            else return;
            event.preventDefault();
            return;
        }
        if (!target.matches(".schedule-page :is(.month-grid, .annual-month) button")) return;
        const offset = {ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7}[key];
        if (!offset) return;
        const dates = [...target.closest(".schedule-surface").querySelectorAll(".month-cell, .annual-month button")];
        event.preventDefault();
        dates[dates.indexOf(target) + offset]?.focus();
    });

    // 日・週の HTML に含まれる詳細を使う。週の表は行が時刻順なので、日付で安定ソートする。
    function openLesson(trigger) {
        const lessons = [...trigger.closest("table").querySelectorAll("[data-lesson]")]
            .sort((a, b) => a.dataset.lesson.localeCompare(b.dataset.lesson));
        const dialog = document.getElementById("lesson-dialog");
        const detail = dialog.querySelector("#lesson-detail");
        const previous = dialog.querySelector("[data-lesson-prev]");
        const next = dialog.querySelector("[data-lesson-next]");
        const position = dialog.querySelector("[data-lesson-position]");
        let index = lessons.indexOf(trigger);

        function show(direction) {
            index += direction;
            const template = lessons[index].nextElementSibling;
            detail.replaceChildren(template.content.cloneNode(true));
            window.dashboardI18n?.applyTo(detail);
            position.textContent = (index + 1) + " / " + lessons.length;
            const focused = document.activeElement;
            previous.disabled = index === 0;
            next.disabled = index === lessons.length - 1;
            if (!dialog.open) dialog.showModal();
            if (focused === previous && previous.disabled) next.focus({ preventScroll: true });
            if (focused === next && next.disabled) previous.focus({ preventScroll: true });
            dialog.querySelector(".modal-box").scrollTop = 0;
            detail.dispatchEvent(new CustomEvent("timetable:lesson", { bubbles: true, detail: { direction } }));
        }

        previous.onclick = () => show(-1);
        next.onclick = () => show(1);
        dialog.onclose = () => {
            if (dialog.open) return;
            previous.onclick = next.onclick = dialog.onclose = null;
            detail.replaceChildren();
        };
        show(0);
    }

    document.addEventListener("click", event => {
        const trigger = event.target.closest(".schedule-page [data-lesson]");
        if (trigger) openLesson(trigger);
    });
})();

// 教職員の編集画面では、表示中の対象と未反映の絞り込み条件を混同させない。
(() => {
    "use strict";
    function syncFilters() {
        const date = document.querySelector("[data-change-date]");
        const choice = document.querySelector("[data-plan-filter]");
        const help = document.querySelector("[data-filter-help]");
        if (!help) return;
        const changedDate = date && date.value !== date.defaultValue;
        const changedCourse = choice && choice.selectedIndex !== Math.max(0,
            [...choice.options].findIndex(option => option.defaultSelected));
        const course = document.querySelector("[data-change-course]");
        if (course) course.hidden = changedDate;
        help.hidden = !changedDate && !changedCourse;
        const plan = document.querySelector("[data-change-plan]");
        if (plan) plan.hidden = !help.hidden;
    }

    function syncRange(form) {
        const [start, end] = form.querySelectorAll('input[type="date"]');
        end.min = start.value || start.min;
    }

    function syncSlot(form) {
        const { display, event, eventName } = form.elements;
        const isEvent = display.value === "EVENT";
        form.querySelector("[data-change-event]").hidden = !isEvent;
        // 日別変更では、既存の行事への参加と新規作成のうち一方だけを送る。
        if (!isEvent) event.value = "0";
        eventName.disabled = !isEvent || event.value !== "0";
        eventName.required = !eventName.disabled;
    }

    function syncEditing() {
        syncFilters();
        document.querySelectorAll("[data-date-range]").forEach(syncRange);
        document.querySelectorAll("[data-change-slot]").forEach(syncSlot);
    }
    syncEditing();
    document.addEventListener("htmx:load", syncEditing);
    document.addEventListener("htmx:historyRestore", syncEditing);
    window.addEventListener("pageshow", syncEditing);
    document.addEventListener("change", ({target}) => {
        if (target.matches("[data-change-date], [data-plan-filter]")) syncFilters();
        if (target.matches('[data-date-range] input[type="date"]')) syncRange(target.form);
        if (target.matches("[data-change-slot] select")) syncSlot(target.form);
    });

    function invalid(input, message) {
        input.setCustomValidity(window.dashboardI18n?.translate(message) ?? message);
        input.reportValidity();
        input.setCustomValidity("");
    }

    let confirmed;
    document.addEventListener("submit", e => {
        const {target: form, submitter} = e;
        if (form.matches("[data-calendar-edit]")) {
            const {kind, itemKind} = form.elements;
            const name = form.elements.namedItem("name");
            if (!kind.value && !name.value.trim() && !itemKind.value.trim()) {
                e.preventDefault();
                invalid(kind, "開校状態を選択するか、予定の種別と名称の両方を入力してください。");
            } else if (Boolean(name.value.trim()) !== Boolean(itemKind.value.trim())) {
                e.preventDefault();
                invalid(name.value.trim() ? itemKind : name, "予定種別と予定名を両方入力してください。");
            }
            return;
        }
        if (!form.matches("[data-change-slot]") || submitter === confirmed) return;
        e.preventDefault();
        if (!submitter) return;
        const {content, display, event, eventName} = form.elements;
        const action = submitter.value;
        if (action === "SAVE" && content.value === "0") {
            invalid(content, "採用する週時間割の配置を選択してください。");
            return;
        }
        if (action === "SAVE" && !eventName.disabled && !eventName.value.trim()) {
            invalid(eventName, "同日の行事を選ぶか、新しい行事名を入力してください。");
            return;
        }
        const dialog = document.getElementById("change-review");
        const section = form.closest("section");
        const summary = section.querySelector("[id^=change-slot]");
        const label = submitter.textContent.trim();
        const after = [label];
        if (action === "SAVE") {
            after[0] = display.selectedOptions[0].text;
            if (display.value === "EVENT") after.push(event.value === "0" ? eventName.value.trim() : event.selectedOptions[0].text);
            after.push(content.selectedOptions[0].text);
        } else if (action === "RESTORE" && form.dataset.original !== "0") {
            after.push([...content.options].find(option => option.value === form.dataset.original)?.text);
        }
        dialog.querySelector("[data-review-target]").textContent = document.querySelector("[data-change-title]").textContent
            + "　" + section.querySelector("[data-change-period]").textContent;
        dialog.querySelector("[data-review-before]").textContent = summary.textContent.trim().replace(/\s+/g, " ");
        dialog.querySelector("[data-review-after]").textContent = after.join("　");
        dialog.querySelector("[data-review-action]").textContent = label;
        // Esc で直前の確定結果を再利用しない。保存時には元の送信ボタンの値を保つ。
        dialog.returnValue = "";
        dialog.addEventListener("close", () => {
            if (dialog.returnValue !== "confirm" || !form.isConnected) return;
            confirmed = submitter;
            try { form.requestSubmit(submitter); }
            finally { confirmed = null; }
        }, {once:true});
        dialog.showModal();
    });
})();

// 裏面の連絡先は離脱後に表示し続けない。軽減設定でも同じ操作で両面を読める。
(() => {
    function flip(card, reverse) {
        card.setAttribute("aria-pressed", String(reverse));
        card.setAttribute("aria-describedby", reverse ? "id-back" : "id-front");
        card.querySelector("#id-front").setAttribute("aria-hidden", String(reverse));
        card.querySelector("#id-back").setAttribute("aria-hidden", String(!reverse));
    }
    function conceal() {
        const card = document.querySelector("[data-student-card]");
        if (!card) return;
        // 離脱・履歴保存の際は反転途中でも即座に表面へ戻す。
        card.setAttribute("data-concealed", "");
        flip(card, false);
    }
    document.addEventListener("click", ({target}) => {
        const card = target.closest("[data-student-card]");
        if (!card) return;
        card.removeAttribute("data-concealed");
        flip(card, card.getAttribute("aria-pressed") !== "true");
    });
    document.addEventListener("focusout", ({target}) => {
        if (target.matches("[data-student-card]")) conceal();
    });
    document.addEventListener("keydown", event => {
        if (event.key === "Escape" && event.target.matches("[data-student-card]")) conceal();
    });
    document.addEventListener("visibilitychange", () => { if (document.hidden) conceal(); });
    document.addEventListener("htmx:beforeHistorySave", conceal);
    window.addEventListener("pagehide", conceal);
})();

window.dashboardMotion?.("[data-student-card]", card => {
    if (!matchMedia("(hover: hover) and (pointer: fine)").matches) return;
    const listeners = new AbortController();
    const options = {signal:listeners.signal};
    const tilt = {duration:.22, ease:"power2.out"};
    const pitch = gsap.quickTo(card, "rotationX", tilt);
    const yaw = gsap.quickTo(card, "rotationY", tilt);
    function reset() {
        pitch(0);
        yaw(0);
    }
    card.addEventListener("pointermove", e => {
        if (e.pointerType === "touch") return;
        const box = card.parentElement.getBoundingClientRect();
        pitch((.5 - (e.clientY - box.top) / box.height) * 8);
        yaw(((e.clientX - box.left) / box.width - .5) * 8);
    }, options);
    card.addEventListener("pointerleave", reset, options);
    card.addEventListener("pointercancel", reset, options);
    return () => listeners.abort();
});

window.dashboardMotion?.(".portal-home", root => {
    const agenda = root.querySelector("[data-home-agenda]");
    if (!agenda) return;
    const entry = gsap.timeline({defaults:{ease:"power3.out", clearProps:"transform,opacity"}});
    entry.from(agenda, {y:10, opacity:.65, duration:.34});
    const identity = root.querySelector(".student-id");
    if (identity) {
        entry.from(identity, {y:14, duration:.46}, .06);
        const glint = identity.querySelector(".id-glint");
        if (glint) entry.fromTo(glint, {xPercent:-100, opacity:1},
            {xPercent:100, duration:.54, ease:"power2.inOut"}, .14);
    }

    // 時刻の再計算や言語変更だけでは繰り返さず、現在地が移ったときだけ印を強調する。
    let current, pulse;
    function mark() {
        const pin = agenda.querySelector('[aria-current="time"] .agenda-pin');
        if (pin === current) return;
        pulse?.revert();
        current = pin;
        pulse = pin && gsap.from(pin, {scale:1.5, duration:.32, ease:"power2.out", clearProps:"transform"});
    }
    const clock = new MutationObserver(mark);
    clock.observe(agenda, {subtree:true, attributeFilter:["aria-current"]});
    mark();

    // 折り返し位置が端末ごとに異なるため、各欄が見えたときに一度だけ描く。
    const reveals = [];
    const visible = new IntersectionObserver(entries => {
        for (const {target, isIntersecting} of entries) {
            if (!isIntersecting || !target.isConnected) continue;
            visible.unobserve(target);
            reveals.push(gsap.context(() => {
                const heading = target.querySelector(".workspace-head");
                if (heading) gsap.from(heading, {y:4, opacity:.78, duration:.18, ease:"power2.out", clearProps:"transform,opacity"});
                const arcs = target.querySelectorAll(".plot-arc");
                if (arcs.length) gsap.from(arcs, {
                    strokeDashoffset:(_, arc) => parseFloat(arc.getAttribute("stroke-dasharray")),
                    duration:.4, ease:"power2.out", clearProps:"strokeDashoffset"
                });
                const bars = target.querySelectorAll(".career-comparison dd i");
                if (bars.length) gsap.from(bars, {scaleX:0, transformOrigin:"left center", duration:.4,
                    ease:"power2.out", clearProps:"transform,transformOrigin"});
                const items = [...target.querySelectorAll(".home-company .step, .cert-seal")].slice(0, 6);
                if (items.length) gsap.from(items, {y:4, opacity:.7, duration:.2, stagger:.025,
                    ease:"power2.out", clearProps:"transform,opacity"});
            }, target));
        }
    });
    for (const section of root.querySelectorAll('.home-plots, [data-animate="home-section"]')) visible.observe(section);
    return () => {
        clock.disconnect();
        pulse?.revert();
        visible.disconnect();
        visible.takeRecords();
        for (const scene of reveals) scene.revert();
    };
});

window.dashboardMotion?.(".schedule-page", root => {
    // 固定した時限・曜日の上で、新しい期間と予定印だけが際立つようにする。
    const surface = root.querySelector('[data-animate="schedule"]');
    const focus = surface.querySelector(".school-day time, .class-grid.week [aria-current=date] time, .month-cell[aria-current=date] time");
    const markers = [...surface.querySelectorAll(".annual-month button i")].slice(0, 8);
    const enter = gsap.timeline({defaults: {ease:"power2.out", clearProps:"transform,opacity"}});
    enter.from(surface, {opacity:.78, duration:.16});
    if (focus) enter.from(focus, {y:-3, opacity:.65, duration:.19}, .035);
    if (markers.length) enter.from(markers, {scaleX:.2, duration:.18, stagger:{amount:.12}}, .045);

    const listeners = new AbortController();
    const options = {signal:listeners.signal};
    const active = new Map();
    function stop(dialog) {
        active.get(dialog)?.revert();
        active.delete(dialog);
    }
    function reveal(dialog, element, y) {
        stop(dialog);
        const tween = gsap.from(element, {
            y, opacity:.64, duration:.17, ease:"power2.out", clearProps:"transform,opacity",
            onComplete: () => active.delete(dialog)
        });
        active.set(dialog, tween);
    }
    root.addEventListener("htmx:afterSwap", ({target}) => {
        const dialog = target.closest("#schedule-dialog[open]");
        // ダイアログの開閉は CSS が担当し、取得した予定だけを示す。
        if (dialog && target.id === "schedule-detail") reveal(dialog, target, 5);
    }, options);
    root.addEventListener("timetable:lesson", ({target, detail:{direction}}) => {
        const dialog = target.closest("#lesson-dialog[open]");
        if (dialog && direction) reveal(dialog, target, direction * 9);
    }, options);
    root.addEventListener("close", ({target}) => {
        if (!target.open) stop(target);
    }, {...options, capture:true});
    return () => {
        listeners.abort();
        for (const dialog of active.keys()) stop(dialog);
    };
});
