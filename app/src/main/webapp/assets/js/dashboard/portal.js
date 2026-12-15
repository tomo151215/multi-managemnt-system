(() => {
    "use strict";
    let active;
    function shrink() {
        if (!active) return;
        active.style.removeProperty("height");
        active.setAttribute("aria-expanded","false");
        active.firstElementChild.style.removeProperty("translate");
        active = null;
    }
    document.addEventListener("click", event => {
        const slot = event.target.closest(".lesson-slot");
        const wasOpen = slot === active;
        shrink();
        if (!slot || wasOpen) return;
        active = slot;
        slot.style.height = slot.offsetHeight + "px";
        slot.setAttribute("aria-expanded","true");
        const tile = slot.firstElementChild;
        const bounds = slot.closest(".modal-box, .dashboard-content").getBoundingClientRect();
        const box = tile.getBoundingClientRect();
        const dx = Math.max(bounds.left + 10 - box.left, Math.min(0, bounds.right - 16 - box.right));
        const dy = Math.max(bounds.top + 10 - box.top, Math.min(0, bounds.bottom - 10 - box.bottom));
        tile.style.translate = dx + "px " + dy + "px";
    });
    document.addEventListener("keydown", event => {
        if (event.key !== "Escape" || !active) return;
        event.preventDefault();
        shrink();
    });
    document.addEventListener("focusin", e => { if (!active?.contains(e.target)) shrink(); });
    window.addEventListener("resize", shrink);
    document.addEventListener("htmx:beforeSwap", shrink);
    document.addEventListener("change", ({target}) => {
        if (target.id === "schedule-date" && target.validity.valid) target.form.requestSubmit();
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
        const trigger = event.target.closest("#student-schedule [data-lesson]");
        if (trigger) openLesson(trigger);
    });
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
    gsap.from(agenda, {y:5, opacity:.8, duration:.19, ease:"power2.out", clearProps:"transform,opacity"});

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
        for (const scene of reveals) scene.revert();
    };
});

window.dashboardMotion?.("#student-schedule", root => {
    // 固定した時限・曜日の上で、新しい期間と予定印だけが際立つようにする。
    const surface = root.querySelector('[data-animate="schedule"]');
    const focus = surface.querySelector(".school-day time, .class-grid.week [aria-current=date] time, .month-cell[aria-current=date] time");
    const markers = surface.querySelectorAll(".annual-month button i");
    const enter = gsap.timeline({defaults: {ease:"power2.out", clearProps:"transform,opacity"}});
    enter.from(surface, {y:4, opacity:.78, duration:.16});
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
        // ダイアログ自体の登場は workspace.js が担当する。
        if (dialog && target.id === "schedule-detail") reveal(dialog, target, 5);
    }, options);
    root.addEventListener("timetable:lesson", ({target, detail:{direction}}) => {
        const dialog = target.closest("#lesson-dialog[open]");
        if (dialog) reveal(dialog, direction ? target : dialog.querySelector(".modal-box"), direction ? direction * 9 : 14);
    }, options);
    root.addEventListener("close", ({target}) => {
        if (!target.open) stop(target);
    }, {...options, capture:true});
    return () => {
        listeners.abort();
        for (const dialog of active.keys()) stop(dialog);
    };
});
