(() => {
    "use strict";
    const shell = document.getElementById("dashboard-shell");
    const button = document.getElementById("dashboard-menu-toggle");
    const menu = document.getElementById("dashboard-menu");
    const mobile = matchMedia("(width < 64rem)");
    const storageKey = "campus-sidebar-collapsed";

    function updateToggleLabel() {
        const collapsed = shell.classList.contains("is-collapsed");
        const label = collapsed ? "メニューを展開する" : "メニューを折りたたむ";
        button.setAttribute("aria-label", window.dashboardI18n?.translate(label) ?? label);
    }

    function setCollapsed(collapsed, remember = false) {
        shell.classList.toggle("is-collapsed", collapsed);
        button.setAttribute("aria-expanded", String(!collapsed));
        updateToggleLabel();
        markVisiblePage();
        if (remember && !mobile.matches) {
            try {
                localStorage.setItem(storageKey, String(collapsed));
            } catch {
                // 開閉操作は保存できなくても有効。
            }
        }
    }

    // 非表示の子リンクだけに現在地を付けると、下部ナビや折りたたみ時に読み上げられない。
    function markVisiblePage() {
        const selected = menu.querySelector("[data-selected-page]");
        if (!selected) return;
        const group = selected.closest("details");
        const hidden = group && (!group.open || mobile.matches || shell.classList.contains("is-collapsed"));
        const visible = hidden ? group.previousElementSibling : selected;
        menu.querySelectorAll("[aria-current]").forEach(link => {
            if (link !== visible) link.removeAttribute("aria-current");
        });
        visible.setAttribute("aria-current", "page");
    }

    function restore() {
        let collapsed = false;
        try {
            collapsed = localStorage.getItem(storageKey) === "true";
        } catch {
            // 保存領域が使えないときは画面幅に従う。
        }
        setCollapsed(!mobile.matches && collapsed);
        menu.querySelectorAll("details").forEach(group => {
            group.open = !mobile.matches && !!group.querySelector("[data-selected-page], [aria-current]");
        });
        markVisiblePage();
    }

    button.addEventListener("click", () => {
        setCollapsed(!shell.classList.contains("is-collapsed"), true);
    });

    menu.addEventListener("toggle", markVisiblePage, true);
    menu.addEventListener("campus:pagechange", markVisiblePage);
    menu.addEventListener("keydown", event => {
        if (event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
        const link = event.target.closest("[data-index]");
        if (mobile.matches && link && ["ArrowLeft", "ArrowRight"].includes(event.key)) {
            const links = Array.from(menu.querySelectorAll("[data-index]"));
            const step = event.key === "ArrowRight" ? 1 : -1;
            event.preventDefault();
            links[(links.indexOf(link) + step + links.length) % links.length].focus();
            return;
        }
        if (event.key === "ArrowRight" && link?.nextElementSibling?.matches("details")
                && !mobile.matches && !shell.classList.contains("is-collapsed")) {
            event.preventDefault();
            const group = link.nextElementSibling;
            group.open = true;
            (group.querySelector("[data-selected-page]") ?? group.querySelector("a"))?.focus();
            return;
        }
        const group = event.target.closest("details");
        if (!group?.open || !["Escape", "ArrowLeft"].includes(event.key)) return;
        event.preventDefault();
        group.open = false;
        const target = event.key === "Escape" ? group.querySelector("summary") : group.previousElementSibling;
        target.focus();
    });
    window.addEventListener("campus:languagechange", updateToggleLabel);
    mobile.addEventListener("change", restore);
    restore();
})();
