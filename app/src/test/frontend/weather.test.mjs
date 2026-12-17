import test from "node:test";
import assert from "node:assert/strict";
import { temperature } from "../../main/webapp/assets/js/weather/view.js";
import { createWeatherStore, forecastDays, trend, weatherType } from "../../main/webapp/assets/js/weather/forecast.js";

test("日付は日本時間で照合し、掲載期間外の予報は空欄にする", () => {
    const today = { date: "2026-12-31", telop: "晴" };
    const tomorrow = { date: "2027-01-01", telop: "曇" };
    const days = [today, tomorrow];
    assert.deepEqual(forecastDays(days, new Date("2026-12-31T14:59:59Z")),
        [today, tomorrow, { date: "2027-01-02" }]);
    assert.deepEqual(forecastDays(days, new Date("2026-12-31T15:00:00Z")),
        [tomorrow, { date: "2027-01-02" }, { date: "2027-01-03" }]);
});

test("気温の前日比は0度も比較し、欠測時は矢印を出さない", () => {
    assert.equal(trend(0, -1), "↑");
    assert.equal(trend(-1, 0), "↓");
    assert.equal(trend(0, 0), "→");
    assert.equal(trend(null, 10), "");
    assert.equal(trend(10, undefined), "");
});

test("複合的な天気と未発表を区別する", () => {
    assert.equal(weatherType("曇時々晴"), "partlyCloudy");
    assert.equal(weatherType("晴のち雨"), "sunRain");
    assert.equal(weatherType("曇時々雨"), "rain");
    assert.equal(weatherType("雨か雪"), "snow");
    assert.equal(weatherType("雨で雷を伴う"), "storm");
    assert.equal(weatherType(undefined), "unknown");
});

test("連打を一つのリクエストにまとめ、期限切れ後の通信失敗では前回値を残す", async t => {
    let now = 0;
    t.mock.method(Date, "now", () => now);
    const days = [{ date: "2026-12-31", high: 15, low: null }];
    const request = t.mock.fn(async () => {
        if (now > 0) throw new Error("offline");
        return { days, refreshInSeconds: 21600, stale: false };
    });
    const store = createWeatherStore(request);
    assert.equal(request.mock.callCount(), 0);
    assert.equal(store.fetch(), store.fetch());
    await store.fetch();
    now += 21600000 - 1;
    assert.equal(store.expired, false);
    await store.fetch();
    assert.equal(request.mock.callCount(), 1);
    now++;
    assert.equal(store.expired, true);
    await store.fetch();
    assert.equal(request.mock.callCount(), 2);
    assert.equal(store.value.stale, true);
    assert.deepEqual(store.value.days, days);
    assert.equal(store.expired, false);
});

test("上昇・横ばい・下降の矢印は同じSVGを中心で回転し、比較不能なら省く", t => {
    function element(namespaceURI) {
        return {
            namespaceURI,
            setAttribute(key, value) { this[key] = value; },
            append(child) { this.child = child; }
        };
    }
    globalThis.window = {};
    globalThis.document = { createElement: element, createElementNS: element };
    t.after(() => {
        delete globalThis.window;
        delete globalThis.document;
    });
    const icons = [1, 0, -1].map(value => temperature(value, 0, "high").child);
    assert.ok(icons.every(icon => icon.viewBox === "0 0 16 16" && icon["aria-hidden"] === "true"));
    assert.equal(new Set(icons.map(icon => icon.child.d)).size, 1);
    assert.deepEqual(icons.map(icon => icon.child.transform),
        ["rotate(-90 8 8)", "rotate(0 8 8)", "rotate(90 8 8)"]);
    assert.equal(temperature(null, 0, "high").child, undefined);
    assert.equal(temperature(10, undefined, "low").child, undefined);
    assert.match(temperature(0, 0, "low").title, /前日と同じ/);
});
