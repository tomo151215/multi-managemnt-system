window.dashboardMotion?.("[data-booking-form]", form => {
    const dialog = form.closest("dialog");
    const fields = [form.elements.from, form.elements.until];
    const highlight = gsap.from(fields, {
        y:3, opacity:.72, duration:.18, ease:"power2.out", clearProps:"transform,opacity",
        immediateRender:false, paused:true
    });
    const play = () => highlight.restart();
    const stop = () => { if (!dialog.open) highlight.progress(1).pause(); };
    form.addEventListener("booking:fit", play);
    dialog.addEventListener("close", stop);
    return () => {
        form.removeEventListener("booking:fit", play);
        dialog.removeEventListener("close", stop);
    };
});

window.dashboardMotion?.(".student-career, .staff-career", root => {
    // 長い一覧では先頭だけに視線を誘導し、後続の行はすぐ読めるようにする。
    function reveal(selector, delay = 0) {
        const items = [...root.querySelectorAll(selector)].slice(0, 6);
        if (!items.length) return;
        gsap.from(items, {y:5, opacity:.72, delay, duration:.2, stagger:.026,
            ease:"power2.out", clearProps:"transform,opacity"});
    }
    reveal(".career-app, .document-desks > *, .resume-editor, [aria-labelledby=preview-heading] .workspace-head");
    reveal("ol.stage-track .step");
    reveal(".selection-records > li .selection-index", .09);

    // 集計が一覧の下に配置されても、画面に入った際に全指標を同じ速度で比較できる。
    const comparison = root.querySelector(".career-comparison");
    let graph;
    const visible = new IntersectionObserver(entries => {
        if (!entries.some(entry => entry.isIntersecting)) return;
        visible.disconnect();
        const bars = comparison.querySelectorAll("dd i, dd svg rect");
        if (bars.length) graph = gsap.from(bars, {
            scaleX:0, transformOrigin:"left center", duration:.42, ease:"power2.out",
            clearProps:"transform,transformOrigin"
        });
    });
    if (comparison) visible.observe(comparison);

    // 非同期の空き教室と企業選択で追加された欄だけを強調する。
    const fields = new Map();
    const changes = new MutationObserver(records => {
        for (const node of new Set(records.map(record => record.target))) {
            fields.get(node)?.revert();
            fields.delete(node);
            if (node.closest("[hidden]") || !node.childElementCount) continue;
            fields.set(node, gsap.from(node, {y:4, opacity:.7, duration:.16, ease:"power2.out",
                clearProps:"transform,opacity", onComplete:() => fields.delete(node)}));
        }
    });
    for (const field of root.querySelectorAll("[data-office-picker],[data-office-fields],[data-new-company],[data-room-chooser]")) {
        changes.observe(field, {attributeFilter:["hidden"]});
    }
    for (const list of root.querySelectorAll(".room-options")) changes.observe(list, {childList:true});
    return () => {
        changes.disconnect();
        visible.disconnect();
        visible.takeRecords();
        graph?.revert();
        for (const tween of fields.values()) tween.revert();
    };
});
