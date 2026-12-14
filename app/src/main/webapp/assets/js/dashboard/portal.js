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
})();
