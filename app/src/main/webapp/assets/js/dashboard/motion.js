(() => {
    "use strict";
    if (!window.gsap || window.dashboardMotion) return;
    const motion = matchMedia("(prefers-reduced-motion: no-preference)");
    const scenes = new Map();
    const active = new Map();

    // 差し替わる要素を単位とする。setup が返す解除関数も context.revert() で実行される。
    function start(root, setup) {
        if (active.has(root)) return;
        const context = gsap.context(() => setup(root), root);
        active.set(root, { context, setup });
    }
    function mount(scope, registrations = scenes) {
        if (!motion.matches || !scope?.isConnected) return;
        for (const [selector, setup] of registrations) {
            if (scope.matches?.(selector)) start(scope, setup);
            for (const root of scope.querySelectorAll(selector)) start(root, setup);
        }
    }
    function dispose(scope) {
        for (const [root, { context }] of active) {
            if (!root.isConnected || scope.contains(root)) {
                active.delete(root);
                context.revert();
            }
        }
    }
    function beforeSave(event) {
        const scope = event.detail?.historyElt ?? document.querySelector("[hx-history-elt]") ?? document;
        const saved = [...active].filter(([root]) => scope.contains(root));
        dispose(scope);
        // 保存時に演出の途中状態を残さず、部分更新で生き残った要素だけ再登録する。
        // 新しい要素の初期化は通常の htmx:load に任せる。
        queueMicrotask(() => {
            if (!motion.matches) return;
            for (const [root, { setup }] of saved) {
                if (root.isConnected) start(root, setup);
            }
        });
    }
    window.dashboardMotion = (selector, setup) => {
        scenes.set(selector, setup);
        mount(document, [[selector, setup]]);
    };
    document.addEventListener("htmx:beforeCleanupElement", e => dispose(e.target));
    document.addEventListener("htmx:load", e => mount(e.detail?.elt ?? e.target));
    document.addEventListener("htmx:historyRestore", () => mount(document));
    document.addEventListener("htmx:beforeHistorySave", beforeSave);
    window.addEventListener("pagehide", () => dispose(document));
    window.addEventListener("pageshow", () => mount(document));
    motion.addEventListener("change", () => motion.matches ? mount(document) : dispose(document));
})();
