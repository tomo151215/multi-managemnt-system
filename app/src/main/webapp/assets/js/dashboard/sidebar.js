(() => {
    "use strict";
    const menu = document.getElementById("dashboard-menu");
    if (!menu) return;
    // Tab でも全項目に到達できる。矢印移動では実際の段数・RTL を反映する。
    menu.addEventListener("keydown", event => {
        if (event.altKey || event.metaKey || event.ctrlKey) return;
        const links = [...menu.querySelectorAll("a[data-menu-key]")];
        const index = links.indexOf(event.target);
        if (index < 0) return;
        const columns = getComputedStyle(menu.querySelector("ul")).gridTemplateColumns.split(" ").length;
        const direction = getComputedStyle(menu).direction === "rtl" ? -1 : 1;
        const next = {
            Home: 0, End: links.length - 1,
            ArrowLeft: index - direction, ArrowRight: index + direction,
            ArrowUp: index - columns, ArrowDown: index + columns,
        }[event.key];
        if (columns === links.length && ["ArrowUp", "ArrowDown"].includes(event.key)) return;
        if (!Number.isInteger(next)) return;
        event.preventDefault();
        links[(next + links.length) % links.length].focus();
    });
})();
