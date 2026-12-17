(() => {
    "use strict";
    // ロゴは単一の画像として読み上げる。複製部分はCSSの生成内容だけにとどめる。
    window.dashboardMotion?.('[data-animate="wordmark"]', mark => {
        const text = mark.getAttribute("aria-label");
        const layer = (className, character) => {
            const element = document.createElement("span");
            element.className = className;
            element.setAttribute("aria-hidden", "true");
            if (character) element.dataset.glyph = character;
            return element;
        };
        const letters = Array.from(text, character => {
            const cell = layer("mark-cell", character);
            const top = layer("mark-top");
            top.textContent = character;
            cell.append(top, layer("mark-base", character), layer("mark-echo", character));
            if (character === "O") cell.append(layer("mark-focus"));
            return cell;
        });
        const sweep = layer("mark-sweep");
        mark.replaceChildren(...letters, sweep);

        const parts = name => mark.querySelectorAll(".mark-" + name);
        const reveal = gsap.timeline({ paused: true });
        // 斜めの走査線が通過するたびに字形が二つに分かれ、色の残像を追い越して再結合。
        reveal.fromTo(sweep, { scaleX: 0, transformOrigin: "left" },
            { scaleX: 1, duration: .4, ease: "power1.inOut" })
            .to(sweep, { scaleX: 0, transformOrigin: "right", duration: .36, ease: "power2.inOut" }, .43);
        for (const [name, sign] of [["top", -1], ["base", 1]]) {
            const slices = parts(name);
            reveal.to(slices, { xPercent: sign * 16, yPercent: sign * 20, skewX: -13,
                duration: .14, stagger: .034, ease: "power2.out" }, 0)
                .to(slices, { xPercent: 0, yPercent: 0, skewX: 0, duration: .32,
                    stagger: .034, ease: "back.out(1.35)", clearProps: "transform" }, .14);
        }
        const echoes = parts("echo");
        reveal.fromTo(echoes, { opacity: 0, scaleY: .2, xPercent: -20 },
            { opacity: .68, scaleY: 1, xPercent: 0, duration: .14, stagger: .034, ease: "power2.out" }, 0)
            .to(echoes, { opacity: 0, scaleY: .32, xPercent: 12, duration: .23,
                stagger: .034, ease: "power2.in" }, .14)
            .fromTo(parts("focus"), { scale: 0 }, { scale: 1, stagger: .17,
                duration: .18, ease: "back.out(2)" }, .37)
            .to(parts("focus"), { scale: 0, stagger: .17, duration: .16, ease: "power2.in" }, .66);

        const play = event => {
            if (event.pointerType !== "touch" && !reveal.isActive()) reveal.restart();
        };
        mark.addEventListener("pointerenter", play);
        return () => {
            mark.removeEventListener("pointerenter", play);
            mark.textContent = text;
        };
    });
})();
