(() => {
    "use strict";

    // ヘッダーは本文の部分更新に含まれない。各操作で同じタイムラインを再利用する。
    const bar = document.querySelector(".dashboard-navbar");
    if (!bar) return;
    window.gsap?.matchMedia().add("(prefers-reduced-motion: no-preference) and (any-hover: hover)", () => {
        const wordmark = bar.querySelector('[data-animate="wordmark"]');
        if (!wordmark) return;
        const listeners = new AbortController();
        const options = { signal: listeners.signal };
        const name = wordmark.textContent;
        const letters = Array.from(name, character => {
            const letter = document.createElement("span");
            letter.textContent = character;
            letter.setAttribute("aria-hidden", "true");
            return letter;
        });
        wordmark.setAttribute("role", "img");
        wordmark.setAttribute("aria-label", name);
        wordmark.replaceChildren(...letters);
        const scan = gsap.timeline({ paused: true, defaults: { stagger: .026, ease: "power2.out" } });
        scan.to(letters, { yPercent: -13, skewX: -8, duration: .11 })
            .to(letters, { yPercent: 0, skewX: 0, duration: .21, clearProps: "transform" }, .11);
        wordmark.addEventListener("pointerenter", () => scan.restart(), options);

        return () => {
            listeners.abort();
            wordmark.textContent = name;
            wordmark.removeAttribute("aria-label");
            wordmark.removeAttribute("role");
        };
    });

    // 同じ name の details は排他。外側クリック・フォーカス移動・Esc でも閉じる。
    const panels = bar.querySelectorAll('details[name="navbar-popover"]');
    bar.addEventListener("keydown", event => {
        if (event.key !== "ArrowDown" || !event.target.matches("summary")) return;
        const panel = event.target.closest('details[name="navbar-popover"]');
        if (!panel) return;
        event.preventDefault();
        panel.open = true;
        const choice = panel.querySelector('button[aria-pressed="true"]') ?? panel.querySelector("button");
        choice?.focus();
    });
    function dismissOutside(event) {
        for (const panel of panels) {
            if (panel.open && !panel.contains(event.target)) panel.open = false;
        }
    }
    document.addEventListener("click", dismissOutside, true);
    document.addEventListener("focusin", dismissOutside);
    document.addEventListener("keydown", event => {
        if (event.key !== "Escape") return;
        for (const panel of panels) {
            if (panel.open) {
                panel.open = false;
                panel.querySelector("summary").focus({ preventScroll: true });
            }
        }
    });
})();
