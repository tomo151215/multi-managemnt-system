// 有効期限はアプリサーバーが返す DB 上の残り時間に合わせる。
export function createWeatherStore(url) {
    let forecast;
    let pending;
    let expires = 0;

    async function load() {
        try {
            const response = await fetch(url, { headers: { Accept: "application/json" }, redirect: "error" });
            if (!response.ok) throw new Error("Weather unavailable");
            const data = await response.json();
            if (!Array.isArray(data.days) || !Number.isFinite(data.refreshInSeconds)) {
                throw new Error("Invalid weather data");
            }
            forecast = data;
            expires = Date.now() + Math.max(1, data.refreshInSeconds) * 1000;
        } catch {
            // 通信エラーはヘッダーのほかの操作に影響させない。
            forecast = { days: forecast?.days ?? [], stale: true };
            expires = Date.now() + 60000;
        } finally {
            pending = null;
        }
        return forecast;
    }

    return {
        get value() { return forecast; },
        get expired() { return Date.now() >= expires; },
        fetch() {
            if (forecast && Date.now() < expires) return Promise.resolve(forecast);
            pending ??= load();
            return pending;
        }
    };
}

export function weatherType(telop) {
    if (!telop) return "unknown";
    if (/雷/.test(telop)) return "storm";
    if (/雪|みぞれ/.test(telop)) return "snow";
    if (/雨/.test(telop)) return /晴/.test(telop) ? "sunRain" : "rain";
    if (/晴/.test(telop)) return /曇|くもり/.test(telop) ? "partlyCloudy" : "sun";
    if (/曇|くもり/.test(telop)) return "cloud";
    if (/霧/.test(telop)) return "fog";
    return "unknown";
}

export function trend(value, previous) {
    if (!Number.isFinite(value) || !Number.isFinite(previous)) return "";
    return value === previous ? "→" : value > previous ? "↑" : "↓";
}

const japanDate = new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Tokyo" });

export function forecastDays(days, now) {
    // 時刻ではなく予報日で突き合わせる。日付変更後に昨日の予報を今日として扱わない。
    return [0, 1, 2].map(offset => {
        const date = japanDate.format(now.getTime() + offset * 86400000);
        return days.find(day => day.date === date) ?? { date };
    });
}
