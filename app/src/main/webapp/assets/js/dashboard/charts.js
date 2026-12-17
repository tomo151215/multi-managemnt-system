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

    const translate = value => window.dashboardI18n?.translate(value) ?? value;
    const format = (template, value) => window.dashboardI18n?.format(template, value) ?? template.replace("{0}", value);

    function distribution(canvas) {
        const ja = document.documentElement.lang === "ja";
        const labels = ["応募","現在の内定","累計内定"].map(translate);
        const scope = canvas.closest("#career-stats");
        const table = scope.querySelector("[data-distribution]");
        const rows = [...scope.querySelectorAll("[data-support]")].map(r => r.dataset.support.split(",").map(Number));
        const groups = !ja ? ["0", "1", "2", "3+"] : ["0件", "1件", "2件", "3件以上"];
        table.hidden = false;
        table.caption.textContent = translate("応募・内定件数別の生徒数（人）");
        [translate("件数"), ...labels].forEach((label, i) => {
            table.tHead.rows[0].cells[i].textContent = label;
        });
        const colors = [...table.querySelectorAll("[data-series]")].map(button =>
            getComputedStyle(button).getPropertyValue("--series-color").trim());
        const datasets = groups.map((label, group) => {
            const tr = table.tBodies[0].rows[group];
            const button = tr.querySelector("button");
            button.textContent = label;
            button.setAttribute("aria-label", format("{0}をグラフに表示", label));
            const data = labels.map((_, item) => rows.filter(row => Math.min(3, row[item]) === group).length);
            data.forEach((count, i) => tr.cells[i + 1].textContent = !ja ? count : count + "人");
            return {label, data, maxBarThickness: 56, backgroundColor: colors[group]};
        });
        return {labels, datasets, total: rows.length};
    }

    function animation() {
        return reduced.matches ? false : {
            duration: 360, easing: "easeOutQuart",
            delay: context => context.type === "data" ? context.dataIndex * 35 : 0
        };
    }

    function draw(canvas) {
        if (!canvas.isConnected) return;
        const style = getComputedStyle(canvas);
        const ja = document.documentElement.lang === "ja";
        const {total, ...data} = distribution(canvas);
        canvas.parentElement.hidden = false;
        const options = {
            responsive: true, maintainAspectRatio: false, color: style.color,
            animation: animation(),
            interaction: {mode: "index", intersect: false},
            plugins: {
                legend: {display: false},
                tooltip: {callbacks: {
                    label: ({dataset, parsed}) => {
                        const count = document.documentElement.lang === "en" && parsed.y === 1
                            ? "1 student" : format("{0}人", parsed.y);
                        return dataset.label + (ja ? "　" : ": ") + count;
                    }
                }}
            },
            scales: {
                x: {stacked: true, grid: {display: false}, ticks: {
                    color: style.color, autoSkip: false, maxRotation: 0,
                    callback: i => !ja ? data.labels[i].split(" ") : data.labels[i]
                }},
                // 系列を隠しても母数に対する棒の長さを維持する。
                y: {stacked: true, beginAtZero: true, suggestedMax: total, border: {display: false},
                    grid: {color: style.getPropertyValue("--seam").trim()},
                    ticks: {color: style.color, precision: 0, maxTicksLimit: 5,
                        callback: value => !ja ? value : value + "人"},
                    title: {display: !ja, color: style.color, text: translate("生徒")}}
            }
        };
        const chart = charts.get(canvas);
        if (chart) {
            chart.data.labels = data.labels;
            data.datasets.forEach((dataset, i) => Object.assign(chart.data.datasets[i], dataset));
            chart.options = options;
            chart.update("none");
        } else {
            charts.set(canvas, new Chart(canvas, {type: "bar", data, options}));
            for (const button of canvas.closest("#career-stats").querySelectorAll("[data-series]")) {
                button.disabled = false;
                button.setAttribute("aria-pressed", "true");
            }
        }
    }

    function render() {
        const canvases = [...document.querySelectorAll('canvas[data-chart="support"]')].filter(c => !charts.has(c));
        if (!canvases.length) return;
        const mount = () => canvases.filter(c => !charts.has(c)).forEach(draw);
        if (window.Chart) return mount();
        loadCharts().then(mount, () => {
            library = null;
            for (const canvas of canvases.filter(c => c.isConnected)) {
                canvas.parentElement.hidden = true;
                distribution(canvas);
            }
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
    document.addEventListener("click", event => {
        const button = event.target.closest("[data-distribution] [data-series]");
        if (!button) return;
        const chart = charts.get(button.closest("#career-stats").querySelector("canvas"));
        if (!chart) return;
        const index = Number(button.dataset.series);
        const show = !chart.isDatasetVisible(index);
        button.setAttribute("aria-pressed", String(show));
        chart.setDatasetVisibility(index, show);
        chart.update("none");
    });
    function refresh() {
        document.querySelectorAll('canvas[data-chart="support"]').forEach(canvas => {
            if (charts.has(canvas)) draw(canvas);
            else if (canvas.parentElement.hidden) distribution(canvas);
        });
    }
    new MutationObserver(refresh)
        .observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme"] });
    window.addEventListener("campus:languagechange", refresh);
    // 凡例の選択を保ったまま、実行中の描画も最終値に切り替える。
    reduced.addEventListener("change", () => {
        for (const chart of charts.values()) {
            chart.stop();
            chart.options.animation = animation();
            chart.update("none");
        }
    });
    document.addEventListener("htmx:beforeCleanupElement", event => dispose(event.target));
    document.addEventListener("htmx:afterSettle", render);
    document.addEventListener("htmx:historyRestore", render);
    render();
})();
