(() => {
    "use strict";
    const source = document.currentScript.dataset.chartSrc;
    const reduced = matchMedia("(prefers-reduced-motion: reduce)");
    const charts = new Map();
    let library;

    function loadCharts() {
        if (!library) library = new Promise((resolve, reject) => {
            const script = document.createElement("script");
            script.src = source;
            script.onload = resolve;
            script.onerror = reject;
            document.head.append(script);
        });
        return library;
    }

    function chartData(canvas, color) {
        const en = document.documentElement.lang === "en";
        const labels = en ? ["Applications","Current offers","Total offers"] : ["応募","現在の内定","累計内定"];
        if (canvas.dataset.chart === "support") {
            const rows = [...document.querySelectorAll("[data-support]")].map(r => r.dataset.support.split(",").map(Number));
            return { labels, datasets: ["0件","1件","2件","3件以上"].map((label, group) => ({
                label: en ? ["None", "One", "Two", "Three or more"][group] : label + "（人）", backgroundColor: color(["muted","class","open","job"][group]),
                data: [0,1,2].map(item => rows.filter(row => Math.min(3, row[item]) === group).length), maxBarThickness: 48
            })) };
        }
        if (canvas.dataset.chart === "career") {
            const rows = Array.from(canvas.closest(".career-summary").querySelectorAll("[data-scores]"));
            return { labels: en ? labels : rows.map(r => r.dataset.metric), datasets: (en ? ["Student","Mean","Median"] : ["本人", "平均", "中央値"]).map((label, i) => ({
                label, data: rows.map(r => Number(r.dataset.scores.split(",")[i])),
                backgroundColor: color(["class", "open", "job"][i]), borderRadius: 4, maxBarThickness: 32
            })) };
        }
    }

    function draw(canvas) {
        if (!canvas.isConnected || charts.has(canvas)) return;
        const style = getComputedStyle(canvas);
        const color = name => style.getPropertyValue("--tone-" + name).trim();
        const stacked = canvas.dataset.chart === "support";
        charts.set(canvas, new Chart(canvas, {
            type: "bar", data: chartData(canvas, color),
            options: {
                responsive: true, maintainAspectRatio: false, color: style.color,
                animation: reduced.matches ? false : { duration: 650, easing: "easeOutQuart", delay: context => context.type === "data" ? context.dataIndex * 45 : 0 },
                plugins: { legend: {display: true, position: "bottom",
                    labels: {color: style.color, usePointStyle: true, pointStyle: "circle", boxHeight: 8, boxWidth: 8} } },
                scales: {
                    x: {stacked, grid: {display: false}, ticks: {color: style.color}},
                    y: {stacked, beginAtZero: true, grid: {color: color("muted") + "30"}, ticks: {color: style.color, precision: 0}}
                }
            }
        }));
    }

    function render() {
        const canvases = [...document.querySelectorAll("canvas[data-chart]")].filter(c => !charts.has(c));
        if (!canvases.length) return;
        loadCharts().then(() => canvases.forEach(draw), () => {
            library = null;
            canvases.forEach(c => c.parentElement.textContent = "グラフを読み込めませんでした。");
        });
    }

    function dispose(root) {
        for (const [canvas, chart] of charts) {
            if (!canvas.isConnected || root.contains(canvas)) {
                chart.destroy();
                charts.delete(canvas);
            }
        }
    }
    new MutationObserver(() => { dispose(document); render(); })
        .observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme"] });
    window.addEventListener("campus:languagechange", () => { dispose(document); render(); });
    document.addEventListener("htmx:beforeCleanupElement", event => dispose(event.target));
    document.addEventListener("htmx:afterSettle", render);
    document.addEventListener("htmx:historyRestore", render);
    render();
})();
