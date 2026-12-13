(() => {
    "use strict";
    const shell = document.getElementById("dashboard-shell");
    const button = document.getElementById("dashboard-menu-toggle");
    const menu = document.getElementById("dashboard-menu");
    const mobile = matchMedia("(width < 64rem)");
    const storageKey = "campus-sidebar-collapsed";

    // 開閉とフォーカスはネイティブの details に任せ、展開時だけ選択肢の位置を示す。
    window.gsap?.matchMedia().add("(prefers-reduced-motion: no-preference)", context => {
        context.add("reveal", list => {
            window.gsap.fromTo(list, { y: -4, opacity: 0.65 }, {
                y: 0, opacity: 1, duration: 0.16, ease: "power2.out",
                overwrite: true, clearProps: "transform,opacity"
            });
        });
        const open = event => {
            const group = event.target.closest("details");
            if (mobile.matches || !group?.open || shell.classList.contains("is-collapsed")) return;
            context.reveal(group.querySelector(".dashboard-submenu"));
        };
        menu.addEventListener("toggle", open, true);
        return () => menu.removeEventListener("toggle", open, true);
    });

    function updateToggleLabel() {
        const collapsed = shell.classList.contains("is-collapsed");
        const label = collapsed ? "メニューを展開する" : "メニューを折りたたむ";
        button.setAttribute("aria-label", window.dashboardI18n?.translate(label) ?? label);
    }

    function setCollapsed(collapsed, remember = false) {
        shell.classList.toggle("is-collapsed", collapsed);
        button.setAttribute("aria-expanded", String(!collapsed));
        updateToggleLabel();
        if (remember && !mobile.matches) {
            try {
                localStorage.setItem(storageKey, String(collapsed));
            } catch {
                // 開閉操作は保存できなくても有効。
            }
        }
    }

    function restore() {
        let collapsed = false;
        try {
            collapsed = localStorage.getItem(storageKey) === "true";
        } catch {
            // 保存領域が使えないときは画面幅に従う。
        }
        setCollapsed(!mobile.matches && collapsed);
        menu.querySelectorAll("summary").forEach(summary => {
            summary.tabIndex = mobile.matches ? -1 : 0;
            summary.parentElement.open = !mobile.matches && !!summary.parentElement.querySelector("[aria-current]");
        });
    }

    button.addEventListener("click", () => {
        setCollapsed(!shell.classList.contains("is-collapsed"), true);
    });

    menu.addEventListener("click", event => {
        const summary = event.target.closest("summary");
        if (!summary) return;
        if (mobile.matches) {
            if (!event.target.closest("a")) event.preventDefault();
            return;
        }
        if (shell.classList.contains("is-collapsed")) setCollapsed(false, true);
        if (event.target.closest("a")) summary.parentElement.open = true;
    });
    window.addEventListener("campus:languagechange", updateToggleLabel);
    mobile.addEventListener("change", restore);
    restore();
})();
