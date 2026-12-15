(() => {
    "use strict";

    // ヘッダーは本文の部分更新に含まれない。各操作で同じタイムラインを再利用する。
    window.gsap?.matchMedia().add("(prefers-reduced-motion: no-preference)", () => {
        const listeners = new AbortController();
        const options = { signal: listeners.signal };
        const wordmark = document.querySelector('[data-animate="wordmark"]');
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
        const scan = gsap.timeline({paused:true});
        letters.forEach((letter, i) => {
            const at = i * .032;
            scan.to(letter, {y:-3, skewX:-12, color:"#0eac9c", duration:.095, ease:"power2.out"}, at)
                .to(letter, {y:0, skewX:0, duration:.17, ease:"power2.out", clearProps:"transform,color"}, at + .095);
        });
        wordmark.addEventListener("pointerenter", () => scan.restart(), options);

        for (const button of document.querySelectorAll(".navbar-icon-button,.account-menu-trigger,.dashboard-menu [data-index]")) {
            const icon = button.matches("[data-index]") ? button.querySelector("svg") : button;
            const lift = gsap.to(icon, {scale:1.08, transformOrigin:"50% 50%", duration:.15, ease:"power2.out", paused:true});
            const update = () => {
                if (button.matches(":focus-visible") || (matchMedia("(hover:hover)").matches && button.matches(":hover"))) lift.play();
                else lift.reverse();
            };
            for (const event of ["pointerenter","pointerleave","focus","blur"]) button.addEventListener(event, update, options);
        }
        return () => {
            listeners.abort();
            wordmark.textContent = name;
            wordmark.removeAttribute("aria-label");
            wordmark.removeAttribute("role");
        };
    });

    // 同じ name の details は排他。外側クリック・フォーカス移動・Esc でも閉じる。
    const panels = document.querySelectorAll('details[name="navbar-popover"]');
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
