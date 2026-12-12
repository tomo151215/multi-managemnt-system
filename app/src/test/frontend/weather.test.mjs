import test from "node:test";
import assert from "node:assert/strict";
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
    const request = t.mock.method(globalThis, "fetch", async () => {
        if (now > 0) throw new Error("offline");
        return { ok: true, json: async () => ({ days, refreshInSeconds: 21600, stale: false }) };
    });
    const store = createWeatherStore("/forecast");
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
