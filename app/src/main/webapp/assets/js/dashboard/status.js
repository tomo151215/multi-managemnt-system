import { createWeatherStore } from "../weather/forecast.js";
import { renderWeather } from "../weather/view.js";

const status = document.getElementById("dashboard-status");
const content = status.querySelector(".status-content");
const steps = status.querySelectorAll(".status-steps > span");
const weather = createWeatherStore(async () => {
    const target = document.getElementById("weather-fragment");
    target.replaceChildren();
    await htmx.ajax("GET", status.dataset.weatherUrl, { source: status, target, swap: "innerHTML" });
    const report = target.querySelector("[data-refresh-seconds]");
    if (!report) throw new Error("Weather unavailable");
    return {
        stale: report.dataset.stale === "true",
        refreshInSeconds: Number(report.dataset.refreshSeconds),
        days: [...report.querySelectorAll("time")].map(day => ({
            date: day.dateTime, telop: day.textContent.trim(),
            high: day.dataset.high ? Number(day.dataset.high) : null,
            low: day.dataset.low ? Number(day.dataset.low) : null
        }))
    };
});
const timeZone = "Asia/Tokyo";
const dates = {
    ja: new Intl.DateTimeFormat("ja-JP", { timeZone, dateStyle: "full" }),
    en: new Intl.DateTimeFormat("en-US", { timeZone, weekday: "short", year: "numeric", month: "short", day: "numeric" })
};
const clock = new Intl.DateTimeFormat("en-GB", { timeZone, timeStyle: "medium", hourCycle: "h23" });
const paths = [
    '<rect x="2" y="4.5" width="20" height="17.5" rx="3.5"/>' +
        '<path class="date-binding" d="M7 2v5m10-5v5M2 9h20"/>' +
        '<g class="date-leaf"><rect x="3" y="10" width="18" height="11" rx="2" stroke="none" fill="var(--color-base-100)"/>' +
        '<text class="date-number" x="12" y="19.2" text-anchor="middle" stroke="none" fill="currentColor"></text></g>',
    '<circle cx="12" cy="12" r="9.5"/>' +
        '<path class="clock-hour" d="M12 12V7.8" stroke-width="2.2"/>' +
        '<path class="clock-minute" d="M12 12V5" stroke-width="1.5"/>'
];
const compact = matchMedia("(width < 48rem)");
const dateNumber = new Intl.DateTimeFormat("en", { timeZone, day: "numeric" });
const shortDates = Object.fromEntries(["ja","en"].map(lang=>[lang, new Intl.DateTimeFormat(lang, {
    timeZone, month:"numeric", day:"numeric", weekday:"short"
})]));
let mode = 0;
let dayKey;
let timer;
let loading = false;

function updateClockHands(value) {
    // デジタル表示と同じ日本時間から、12時を起点に時計回りの角度を求める。
    const [hour, minute, second] = value.split(":").map(Number);
    const minutes = minute + second / 60;
    const hourAngle = (hour % 12 + minutes / 60) * 30;
    content.querySelector(".clock-hour").setAttribute("transform", "rotate(" + hourAngle + " 12 12)");
    content.querySelector(".clock-minute").setAttribute("transform", "rotate(" + minutes * 6 + " 12 12)");
}

function updateClockDigits(time, value) {
    if (!time.firstChild) {
        time.innerHTML = '<span></span><span class="clock-seconds"></span><span class="clock-seconds"></span>';
    }
    const prefix = value.slice(0, -2);
    if (time.firstChild.textContent !== prefix) time.firstChild.textContent = prefix;
    // 桁ごとに前の数字を残し、変化した桁だけを下から送り出す。
    for (let i = 0; i < 2; i++) {
        const slot = time.children[i + 1];
        const digit = value.at(i - 2);
        if (slot.textContent === digit) continue;
        const next = document.createElement("span");
        if (slot.textContent) next.dataset.previous = slot.textContent;
        next.textContent = digit;
        slot.replaceChildren(next);
    }
}

function renderTime(now, language) {
    if (!content.querySelector("time")) {
        content.innerHTML = '<svg class="status-icon" viewBox="0 0 24 24" aria-hidden="true">' +
            paths[mode] + '</svg><time></time>';
    }
    const time = content.querySelector("time");
    const value = mode === 0 ? (compact.matches ? shortDates : dates)[language].format(now) : clock.format(now);
    if (time.textContent !== value) {
        time.dateTime = now.toISOString();
        if (mode === 1) {
            updateClockHands(value);
            updateClockDigits(time, value);
        } else {
            content.querySelector(".date-number").textContent = dateNumber.format(now);
            time.textContent = value;
        }
    }
    return value;
}

function render() {
    const now = new Date();
    const language = document.documentElement.lang === "en" ? "en" : "ja";
    const en = language === "en";
    dayKey = dates.ja.format(now);
    const label = mode < 2
        ? renderTime(now, language)
        : renderWeather(content, weather.value, now, mode === 3, en);
    if (mode >= 2 && (loading || weather.expired)) status.setAttribute("aria-busy", "true");
    else if (status.hasAttribute("aria-busy")) status.removeAttribute("aria-busy");
    const next = en ? ["Time", "Today's weather", "3-day forecast", "Date"]
        : ["時刻", "今日の天気", "3日間の天気", "日付"];
    status.title = (en ? "Show " : "次の表示　") + next[mode];
    status.setAttribute("aria-label", label + " · " + status.title);
    if (mode >= 2 && weather.expired && !loading) {
        loading = true;
        weather.fetch().then(() => {
            loading = false;
            if (mode >= 2) render();
        });
    }
}

function tick() {
    clearTimeout(timer);
    if (document.hidden) return;
    if (mode === 1 || dates.ja.format(new Date()) !== dayKey || (mode >= 2 && weather.expired && !loading)) {
        render();
    }
    timer = setTimeout(tick, 1000 - Date.now() % 1000 + 10);
}

function showMode() {
    content.replaceChildren();
    status.dataset.mode = ["date", "time", "today", "forecast"][mode];
    steps.forEach((step, index) => step.classList.toggle("current", index === mode));
    render();
}

status.addEventListener("click", () => {
    mode = (mode + 1) % steps.length;
    showMode();
});
window.addEventListener("campus:languagechange", render);
compact.addEventListener("change", () => { if (mode === 0) render(); });
document.addEventListener("visibilitychange", tick);
window.addEventListener("pageshow", tick);
showMode();
tick();
