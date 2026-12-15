import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const script = readFileSync(new URL("../../main/webapp/assets/js/dashboard/agenda.js", import.meta.url), "utf8");

test("日本時間で重複予定・時刻未定・日付変更を区別し、HTMXでホームを離れると時計を止める", () => {
    const events = {};
    const addEventListener = (name, fn) => { events[name] = fn; };
    let time = "2026-12-15T23:45:00Z";
    const rows = [["08:45", "09:00"], ["08:45", "09:30"], ["09:00", ""], ["", ""]]
        .map(([start, end]) => ({
            dataset: { start, end }, querySelector() { return this; },
            setAttribute(name, value) { this[name] = value; },
            removeAttribute(name) { delete this[name]; }
        }));
    let agenda = { dataset: { agendaDate: "2026-12-16" }, querySelector() { return this; }, querySelectorAll: () => rows };
    let refresh;
    const document = { documentElement: { lang: "ja" }, addEventListener, querySelector: () => agenda };
    vm.runInNewContext(script, {
        Date: class extends Date { constructor() { super(time); } },
        document, window: { addEventListener },
        setTimeout(fn) { refresh = fn; return 1; },
        clearTimeout() { refresh = null; }
    });
    assert.deepEqual(rows.map(row => row.dataset.timePhase), ["current", "current", "next", "future"]);
    assert.equal(rows.filter(row => row["aria-current"]).length, 1);
    time = "2026-12-16T00:01:00Z";
    refresh();
    assert.deepEqual(rows.map(row => row.dataset.timePhase), ["past", "current", "started", "future"]);
    document.documentElement.lang = "en";
    events["campus:languagechange"]();
    assert.equal(rows[1].textContent, "Now");
    time = "2026-12-16T15:00:00Z";
    refresh();
    assert.equal(rows.some(row => row["aria-current"]), false);
    assert.match(agenda.textContent, /Refresh/);
    assert.equal(refresh, null);
    time = "2026-12-16T06:00:00Z";
    events["htmx:historyRestore"]();
    assert.equal(typeof refresh, "function");
    agenda = null;
    events["htmx:load"]();
    assert.equal(refresh, null);
});
