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

(() => {
    "use strict";
    if (!window.gsap) return;
    const motion = matchMedia("(prefers-reduced-motion: no-preference)");
    const shown = new WeakSet();

    function reveal(element, from, duration) {
        if (!element || !motion.matches) return;
        gsap.from(element, { ...from, duration, ease: "power2.out", clearProps: "transform,opacity" });
    }

    function reset(scope) {
        if (!scope) return;
        const elements = scope.querySelectorAll('[data-animate="schedule"], .modal-box, #lesson-detail, #schedule-detail');
        gsap.getTweensOf(elements).forEach(tween => {
            tween.revert();
            // daisyUI の scale を GSAP が合成した場合も、終了後は CSS の指定に戻す。
            tween.targets().forEach(element => element.style.removeProperty("transform"));
        });
    }

    function showSchedule() {
        const view = document.querySelector('#student-schedule [data-animate="schedule"]');
        if (!view || shown.has(view)) return;
        shown.add(view);
        reveal(view, { y: 6, opacity: .7 }, .16);
    }

    document.addEventListener("htmx:afterSwap", ({ target }) => {
        if (target.id === "student-schedule" || target.id === "dashboard-page") {
            showSchedule();
        } else if (target.id === "schedule-detail" && target.closest("#student-schedule #schedule-dialog[open]")) {
            // 日別ダイアログ自体は workspace.js の openPanel で動かす。
            reveal(target, { opacity: .55 }, .14);
        }
    });
    document.addEventListener("htmx:historyRestore", showSchedule);
    showSchedule();

    document.addEventListener("timetable:lesson", ({ target, detail: { direction } }) => {
        const dialog = target.closest("#student-schedule #lesson-dialog[open]");
        if (!dialog) return;
        // 連続して授業を切り替えても、直前の移動量や透明度を引き継がない。
        reset(dialog);
        if (direction) {
            reveal(target, { y: direction * 9, opacity: .55 }, .15);
        } else {
            reveal(dialog.querySelector(".modal-box"), { y: 16, opacity: .72 }, .21);
        }
    });

    document.addEventListener("close", ({ target }) => {
        if (!target.open && target.matches("#student-schedule dialog")) reset(target);
    }, true);
    document.addEventListener("htmx:beforeCleanupElement", ({ target }) => {
        if (target.id === "student-schedule") reset(target);
    });
    // アニメーション途中のインラインスタイルを履歴へ保存しない。
    const resetSchedule = () => reset(document.getElementById("student-schedule"));
    document.addEventListener("htmx:beforeHistorySave", resetSchedule);
    window.addEventListener("pagehide", resetSchedule);
    motion.addEventListener("change", resetSchedule);
})();
