import { forecastDays, trend, weatherType } from "./forecast.js";

const translate = text => window.dashboardI18n?.translate(text) ?? text;
const types = {
    sun: "晴れ", cloud: "曇り", partlyCloudy: "晴れ時々曇り", sunRain: "晴れ時々雨",
    rain: "雨", snow: "雪", storm: "雷雨", fog: "霧", unknown: "予報なし"
};

const sun = '<g class="weather-sun"><circle cx="16" cy="16" r="7" fill="currentColor" stroke="none"/>' +
    '<path d="M16 3v3m0 20v3M3 16h3m20 0h3M7 7l2 2m14 14 2 2M7 25l2-2M23 9l2-2"/></g>';
const cloud = '<path class="weather-cloud" fill="currentColor" stroke="none" d="M9 23a6.5 6.5 0 0 1-.4-13A8.5 8.5 0 0 1 25 12a5.6 5.6 0 0 1-.6 11Z"/>';
const sunshine = '<g transform="translate(-1 -1) scale(.74)">' + sun + '</g>';
const drops = '<path class="weather-drops" d="m10 25-1 3m7-3-1 3m7-3-1 3"/>';
const icons = {
    sun,
    cloud,
    partlyCloudy: sunshine + cloud,
    rain: cloud + drops,
    sunRain: sunshine + cloud + drops,
    snow: cloud + '<path class="weather-snow" d="M9 26h.1m7 3h.1m7-3h.1" stroke-width="3"/>',
    storm: cloud + '<path d="m17 18-5 7h5l-2 5 7-8h-5l2-4" fill="#ffd15a" stroke="none"/>',
    fog: '<path d="M6 10h21M3 16h20M9 22h18"/>',
    unknown: '<path d="M10 16h12"/>'
};

// 同じ線分を正方形の中心で回転する。フォントや書字方向で軸・線幅を変えない。
export function temperature(value, previous, kind) {
    const label = translate(kind === "high" ? "最高" : "最低");
    const number = Number.isFinite(value) ? value + "°" : "—";
    const arrow = trend(value, previous);
    const difference = { "↑": "前日より上昇", "↓": "前日より下降", "→": "前日と同じ" }[arrow];
    const element = document.createElement("span");
    element.className = "temperature temperature-" + kind;
    element.dir = "ltr";
    element.textContent = number;
    if (arrow) {
        const degrees = { "↑": -90, "↓": 90, "→": 0 }[arrow];
        const icon = document.createElementNS("http://www.w3.org/2000/svg", "svg");
        icon.setAttribute("viewBox", "0 0 16 16");
        icon.setAttribute("aria-hidden", "true");
        const path = document.createElementNS(icon.namespaceURI, "path");
        path.setAttribute("d", "M2 8h12M9 3l5 5-5 5");
        path.setAttribute("transform", "rotate(" + degrees + " 8 8)");
        icon.append(path);
        element.append(icon);
    }
    const title = label + " " + number + (difference ? " " + translate(difference) : "");
    element.title = title;
    return element;
}

export function renderWeather(container, forecast, now, allDays, language) {
    const city = translate("宮崎市");
    const unavailable = translate("予報なし");
    const days = forecast && forecastDays(forecast.days, now);
    const visibleDays = days?.slice(0, allDays ? 3 : 1);
    if (!visibleDays?.some(day => day.telop || Number.isFinite(day.high) || Number.isFinite(day.low))) {
        const message = document.createElement("span");
        message.className = "forecast-message";
        message.textContent = forecast ? unavailable : translate("読み込み中…");
        if (!forecast) {
            const spinner = document.createElement("span");
            spinner.className = "loading loading-spinner loading-xs";
            spinner.setAttribute("aria-hidden", "true");
            message.prepend(spinner);
        }
        container.replaceChildren(message);
        return city + " · " + message.textContent;
    }
    const labels = ["今日", "明日", "明後日"].map(translate);
    const summary = [city];
    const fragments = document.createDocumentFragment();
    if (!allDays) {
        const location = document.createElement("span");
        location.className = "forecast-city";
        location.textContent = city;
        fragments.append(location);
    }
    if (forecast.stale) {
        const notice = translate("前回予報");
        summary.push(notice);
        const warning = document.createElement("span");
        const detail = document.createElement("span");
        detail.textContent = notice;
        warning.append(detail);
        warning.className = "forecast-stale";
        warning.title = notice;
        fragments.append(warning);
    }
    visibleDays.forEach((day, index) => {
        const type = weatherType(day.telop);
        const description = language === "ja" ? day.telop || unavailable : translate(types[type]);
        const block = document.createElement("span");
        block.className = "forecast-day";
        if (index === 0) block.dataset.today = "true";
        const label = document.createElement("span");
        label.className = "forecast-label";
        label.textContent = language !== "ja" && (index > 0 || allDays)
            ? new Date(day.date + "T12:00:00+09:00").toLocaleDateString(language, { weekday: "short", timeZone: "Asia/Tokyo" })
            : labels[index];

        const icon = document.createElementNS("http://www.w3.org/2000/svg", "svg");
        icon.setAttribute("viewBox", "0 0 32 32");
        icon.setAttribute("class", "forecast-icon weather-" + type);
        icon.setAttribute("aria-hidden", "true");
        icon.innerHTML = icons[type]; // 固定の SVG パスのみ。外部 API の文字列は挿入しない。
        const previous = index > 0 ? days[index - 1] : forecast.days.find(item =>
            item.date === new Date(Date.parse(day.date) - 86400000).toISOString().slice(0, 10));
        const high = temperature(day.high, previous?.high, "high");
        const low = temperature(day.low, previous?.low, "low");
        block.title = labels[index] + " · " + description;
        // 短い曜日でも画面幅を超える言語があるので、狭い端末では日付の数字に替える。
        const date = document.createElement("span");
        date.className = "forecast-short-date";
        date.textContent = new Date(day.date + "T12:00:00+09:00")
            .toLocaleDateString(language, { day: "numeric", timeZone: "Asia/Tokyo" });
        block.append(label, date, icon, high, low);
        fragments.append(block);
        summary.push(block.title, high.title, low.title);
    });
    container.replaceChildren(fragments);
    return summary.join(" ");
}
