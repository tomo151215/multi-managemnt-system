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
        menu.querySelectorAll("[aria-current]").forEach(link => link.removeAttribute("aria-current"));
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
        const group = event.target.closest("details");
        if (event.key !== "Escape" || !group?.open) return;
        group.open = false;
        group.querySelector("summary").focus();
    });
    window.addEventListener("campus:languagechange", updateToggleLabel);
    mobile.addEventListener("change", restore);
    restore();
})();
