(() => {
    "use strict";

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
