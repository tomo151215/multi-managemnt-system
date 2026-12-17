(() => {
    "use strict";
    const clock = new Intl.DateTimeFormat("sv-SE", {
        timeZone: "Asia/Tokyo", hourCycle: "h23", year: "numeric", month: "2-digit", day: "2-digit",
        hour: "2-digit", minute: "2-digit"
    });
    let timer;

    function update() {
        clearTimeout(timer);
        const agenda = document.querySelector("[data-home-agenda]");
        if (!agenda || document.hidden) return;
        const date = new Date();
        const now = Object.fromEntries(clock.formatToParts(date).map(({type, value}) => [type, value]));
        const time = now.hour + ":" + now.minute;
        const today = [now.year, now.month, now.day].join("-");
        const en = !window.dashboardI18n && document.documentElement.lang === "en";
        const translate = value => window.dashboardI18n?.translate(value) ?? value;
        const labels = en
            ? {current:"Now", next:"Next", past:"Ended", started:"Start time passed", future:""}
            : {current:"進行中", next:"次の予定", past:"終了", started:"開始時刻経過", future:""};
        const stale = today !== agenda.dataset.agendaDate;
        const stamp = agenda.querySelector("[data-home-now]");
        stamp.hidden = stale;
        stamp.dateTime = today + "T" + time + "+09:00";
        stamp.textContent = time + " JST";
        const refresh = agenda.querySelector("[data-agenda-refresh]");
        refresh.hidden = !stale;
        if (stale) refresh.textContent = en ? "New day · Refresh Home" : translate("日付が変わりました。ホームを更新");

        let nextStart;
        let marked = false;
        const rows = agenda.querySelectorAll("li[data-start][data-end]");
        // 終了時刻が未確定の予定を含む日は、全件終了とは表示しない。
        const complete = !stale && rows.length > 0 && [...rows].every(({dataset}) =>
            dataset.start && dataset.end && dataset.end.slice(0, 5) <= time);
        agenda.querySelector("[data-agenda-complete]").hidden = !complete;
        for (const row of rows) {
            const start = row.dataset.start.slice(0, 5);
            const end = row.dataset.end.slice(0, 5);
            let phase;
            if (stale || !start) phase = "future";
            else if (start > time) {
                nextStart ??= start;
                phase = start === nextStart ? "next" : "future";
            } else if (!end) phase = time === start ? "current" : "started";
            else phase = time < end ? "current" : "past";
            row.dataset.timePhase = phase;
            row.querySelector("[data-time-state]").textContent = complete ? "" : translate(labels[phase]);
            if (!marked && (phase === "current" || phase === "next")) {
                row.setAttribute("aria-current", "time");
                marked = true;
            } else row.removeAttribute("aria-current");
        }
        if (!stale) timer = setTimeout(update, 60025 - date.getTime() % 60000);
    }
    document.addEventListener("htmx:load", update);
    document.addEventListener("htmx:historyRestore", update);
    document.addEventListener("visibilitychange", update);
    window.addEventListener("campus:languagechange", update);
    window.addEventListener("pageshow", update);
    window.addEventListener("pagehide", () => clearTimeout(timer));
    update();
})();
