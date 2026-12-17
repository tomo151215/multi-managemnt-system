(() => {
    "use strict";

    const mark = document.querySelector(".login-toolbar .brand-wordmark");
    const motion = matchMedia("(prefers-reduced-motion: no-preference)");
    if (!mark || mark.childElementCount || !window.gsap || !motion.matches) return;

    // 同じタブで再ログインするときは完成したワードマークを表示する。
    const key = "panopticon.login.intro";
    try {
        if (sessionStorage.getItem(key)) return;
        sessionStorage.setItem(key, "1");
    } catch {
        // ストレージを利用できない場合もログイン操作を優先する。
        return;
    }

    const text = mark.textContent;
    const style = getComputedStyle(mark);
    const font = `${style.fontSize} ${style.fontFamily}`;
    document.fonts.load(font, text).then(() => {
        // 読み込みが遅れた場合、表示済みの文字を消して再生しない。
        const paint = performance.getEntriesByName("first-contentful-paint")[0];
        if (paint && performance.now() - paint.startTime > 150) return;
        if (!motion.matches || document.hidden || !mark.isConnected) return;

        const label = document.createElement("span");
        label.className = "sr-only";
        label.textContent = text;
        const mask = document.createElement("span");
        mask.setAttribute("aria-hidden", "true");
        mask.style.display = "block";
        mask.style.overflow = "hidden";
        // 字間を含む各文字の幅を保ち、通常のテキストに戻す瞬間のずれを防ぐ。
        const range = document.createRange();
        range.setStart(mark.firstChild, 0);
        let offset = 0;
        for (let i = 0; i < text.length; i++) {
            range.setEnd(mark.firstChild, i + 1);
            const end = range.getBoundingClientRect().width;
            const letter = document.createElement("span");
            letter.style.display = "inline-block";
            letter.style.width = `${end - offset}px`;
            letter.textContent = text[i];
            mask.append(letter);
            offset = end;
        }

        function finish() {
            timeline.kill();
            motion.removeEventListener("change", finish);
            window.removeEventListener("pagehide", finish);
            mark.textContent = text;
        }

        const timeline = gsap.timeline({ onComplete: finish });
        motion.addEventListener("change", finish);
        window.addEventListener("pagehide", finish);
        mark.replaceChildren(label, mask);
        timeline.from(mask.children, {
            yPercent: index => index % 2 ? -100 : 100,
            opacity: 0,
            duration: 0.56,
            stagger: 0.05,
            ease: "power3.out"
        });
    }, () => { /* フォントを取得できなければ元のテキストを保つ。 */ });
})();
