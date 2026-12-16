(() => {
    "use strict";
    if (!window.gsap || window.dashboardMotion) return;
    const motion = matchMedia("(prefers-reduced-motion: no-preference)");
    const scenes = new Map();
    const active = new Map();

    // 画面固有の演出は差し替え単位ごとに登録し、同一要素には重ねない。
    function mount(scope, registrations = scenes) {
        if (!motion.matches || !scope.isConnected) return;
        for (const [selector, setup] of registrations) {
            const targets = scope.matches?.(selector) ? [scope] : scope.querySelectorAll(selector);
            for (const root of targets) {
                if (!active.has(root)) active.set(root, gsap.context(() => setup(root), root));
            }
        }
    }
    function dispose(scope) {
        for (const [root, context] of active) {
            if (!root.isConnected || scope.contains(root)) {
                context.revert();
                active.delete(root);
            }
        }
    }
    window.dashboardMotion = (selector, setup) => {
        scenes.set(selector, setup);
        mount(document, [[selector, setup]]);
    };
    document.addEventListener("htmx:beforeCleanupElement", e => dispose(e.target));
    document.addEventListener("htmx:load", e => mount(e.detail?.elt ?? e.target));
    document.addEventListener("htmx:historyRestore", () => mount(document));
    document.addEventListener("htmx:beforeHistorySave", () => dispose(document));
    window.addEventListener("pagehide", () => dispose(document));
    window.addEventListener("pageshow", () => mount(document));
    motion.addEventListener("change", () => motion.matches ? mount(document) : dispose(document));
})();
