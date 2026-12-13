(() => {
    "use strict";
    const source = document.currentScript.dataset.chartSrc;
    const reduced = matchMedia("(prefers-reduced-motion: reduce)");
    const charts = new Map();
    const initialized = new WeakSet();
    const series = [
        ["PRESENT", "出席", "open"], ["EXCUSED", "公欠", "vacation"], ["LATE", "遅刻", "job"],
        ["EARLY", "早退", "school"], ["ABSENT", "欠席", "holiday"], ["UNCONFIRMED", "未確定", "muted"]
    ];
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

    function activity(group) {
        if (initialized.has(group)) return;
        initialized.add(group);
        const cells = [...group.querySelectorAll("[data-date]")];
        const theme = group.querySelector("[data-activity-theme]");
        const scroll = group.querySelector(".activity-scroll");
        const details = group.querySelector("#activity-detail");
        const paint = () => {
            scroll.dataset.kind = theme.value;
            for (const cell of cells) {
                const n = theme.value === "LESSON" ? cell.childElementCount
                    : [...cell.children].filter(row => row.dataset.status === theme.value).length;
                cell.dataset.level = Math.min(4, n);
                cell.setAttribute("aria-label", cell.dataset.date + "　" + theme.selectedOptions[0].text + " " + n + "件");
            }
        };
        theme.addEventListener("change", paint);
        paint();
        let current;
        const show = cell => {
            if (cell === current || !cell) return;
            current?.setAttribute("aria-pressed", "false");
            current = cell;
            cell.setAttribute("aria-pressed", "true");
            const date = document.createElement("b");
            date.textContent = cell.dataset.date;
            details.replaceChildren(date, ...[...cell.children].map(row => {
                const entry = document.createElement("span");
                entry.textContent = row.textContent;
                entry.dataset.kind = row.dataset.status;
                entry.className = "ink";
                return entry;
            }));
        };
        for (const type of ["pointerover", "focusin", "click"]) {
            scroll.addEventListener(type, e => show(e.target.closest("[data-date]")));
        }
        // 最新の授業を初期位置にし、Tab で数百マスを通過せずに済むようにする。
        if (!cells.length) return;
        const last = cells.at(-1);
        cells.forEach(c => c.tabIndex = c === last ? 0 : -1);
        show(last);
        scroll.scrollLeft = last.getBoundingClientRect().right - scroll.getBoundingClientRect().right + 18;
        scroll.addEventListener("keydown", e => {
            const offset = {ArrowLeft: -7, ArrowRight: 7, ArrowUp: -1, ArrowDown: 1}[e.key];
            if (!offset || !e.target.dataset.date) return;
            e.preventDefault();
            const index = cells.indexOf(e.target);
            let next = index + Math.sign(offset);
            const day = node => Date.parse(node.dataset.date) / 86400000;
            while (cells[next] && Math.abs(day(cells[next]) - day(e.target)) < Math.abs(offset)) next += Math.sign(offset);
            if (cells[next]) {
                cells.forEach(c => c.tabIndex = c === cells[next] ? 0 : -1);
                cells[next].focus();
            }
        });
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
        const statuses = en ? series.map(([key, label, tone]) => [key, window.dashboardI18n.translate(label), tone]) : series;
        const counts = new Map(statuses.map(([key]) => [key, Array(12).fill(0)]));
        for (const cell of canvas.closest("[data-activity]").querySelectorAll("[data-date]")) {
            const month = (Number(cell.dataset.date.slice(5, 7)) + 8) % 12;
            for (const row of cell.children) counts.get(row.dataset.status)[month]++;
        }
        if (canvas.dataset.chart === "breakdown") {
            const totals = series.map(([key]) => counts.get(key).reduce((a, b) => a + b));
            return { labels: statuses.map(([,label], i) => label + " " + totals[i]),
                datasets: [{data: totals, backgroundColor: series.map(([, ,tone]) => color(tone)), borderWidth: 0, spacing: 2}] };
        }
        return { labels: Array.from({length: 12}, (_, i) => ((i+3)%12+1)+(en ? "" : "月")), datasets: statuses.map(([key,label,tone]) =>
            ({label, data: counts.get(key), backgroundColor: color(tone), maxBarThickness: 28, borderRadius: 2})) };
    }

    function draw(canvas) {
        if (!canvas.isConnected || charts.has(canvas)) return;
        const style = getComputedStyle(canvas);
        const color = name => style.getPropertyValue("--tone-" + name).trim();
        const round = canvas.dataset.chart === "breakdown";
        const stacked = ["monthly","support"].includes(canvas.dataset.chart);
        charts.set(canvas, new Chart(canvas, {
            type: round ? "doughnut" : "bar", data: chartData(canvas, color),
            options: {
                responsive: true, maintainAspectRatio: false, color: style.color,
                animation: reduced.matches ? false : { duration: 350 },
                plugins: { legend: {display: canvas.dataset.chart !== "monthly", position: "bottom",
                    labels: {color: style.color, usePointStyle: true, pointStyle: "circle", boxHeight: 8, boxWidth: 8} } },
                scales: round ? {} : {
                    x: {stacked, grid: {display: false}, ticks: {color: style.color}},
                    y: {stacked, beginAtZero: true, grid: {color: color("muted") + "30"}, ticks: {color: style.color, precision: 0}}
                }
            }
        }));
    }

    function render() {
        document.querySelectorAll("[data-activity]").forEach(activity);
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
