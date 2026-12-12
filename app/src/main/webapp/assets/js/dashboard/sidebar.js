(() => {
    "use strict";
    const shell = document.getElementById("dashboard-shell");
    const button = document.getElementById("dashboard-menu-toggle");
    const menu = document.getElementById("dashboard-menu");
    const mobile = matchMedia("(max-width: 767px)");
    const storageKey = "campus-sidebar-collapsed";

    function setGroup(link, open) {
        link.setAttribute("aria-expanded", String(open));
        document.getElementById(link.getAttribute("aria-controls")).hidden = !open;
    }

    function updateToggleLabel() {
        const collapsed = shell.classList.contains("is-collapsed");
        const label = collapsed ? "メニューを展開する" : "メニューを折りたたむ";
        button.setAttribute("aria-label", window.dashboardI18n?.translate(label) ?? label);
    }

    function setCollapsed(collapsed, remember = false) {
        shell.classList.toggle("is-collapsed", collapsed);
        button.setAttribute("aria-expanded", String(!collapsed));
        updateToggleLabel();
        if (collapsed) {
            menu.querySelectorAll('[aria-expanded="true"]').forEach(link => setGroup(link, false));
        }
        // モバイルのオーバーレイを閉じるまで、背後のリンクへフォーカスを移さない。
        const overlay = mobile.matches && !collapsed;
        document.querySelector(".dashboard-navbar").inert = overlay;
        document.getElementById("main-content").inert = overlay;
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
        setCollapsed(mobile.matches || collapsed);
    }

    button.addEventListener("click", () => {
        setCollapsed(!shell.classList.contains("is-collapsed"), true);
    });

    function closeOverlay() {
        setCollapsed(true);
        button.focus({ preventScroll: true });
    }
    shell.querySelector(".sidebar-backdrop").addEventListener("click", closeOverlay);
    document.addEventListener("keydown", event => {
        if (event.key === "Escape" && mobile.matches && !shell.classList.contains("is-collapsed")) {
            closeOverlay();
        }
    });

    // 通常クリックと Enter のみ開閉し、リンクの遷移は HTMX に任せる。
    menu.addEventListener("click", event => {
        const link = event.target.closest("a[data-menu-key]");
        if (!link || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        if (link.hasAttribute("aria-controls")) {
            setCollapsed(false, true);
            setGroup(link, link.getAttribute("aria-expanded") !== "true");
        } else if (mobile.matches) {
            setCollapsed(true);
        }
    });
    window.addEventListener("campus:languagechange", updateToggleLabel);
    mobile.addEventListener("change", restore);
    restore();
})();
