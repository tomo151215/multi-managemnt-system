import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync, readdirSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import vm from "node:vm";

const webapp = fileURLToPath(new URL("../../main/webapp/", import.meta.url));

test("両ロールの本文と共通タグには折りたたみ式の操作を作らない", () => {
    const root = join(webapp, "WEB-INF");
    const files = readdirSync(root, { recursive: true }).filter(name => /\.(?:jspf?|tag)$/.test(name));
    assert.ok(files.length);
    for (const file of files) {
        assert.doesNotMatch(readFileSync(join(root, file), "utf8"),
            /<(?:details|summary)\b|\bclass="[^"]*\b(?:collapse|modal-toggle)\b/i, file);
    }
});

function workspace() {
    const handlers = {};
    const elements = new Map();
    const document = {
        addEventListener(name, fn) { (handlers[name] ??= []).push(fn); },
        getElementById(id) { return elements.get(id); }
    };
    vm.runInNewContext(readFileSync(join(webapp, "assets/js/dashboard/workspace.js"), "utf8"), { document });
    return {
        elements,
        fire(name, target) { handlers[name].forEach(fn => fn({ target })); }
    };
}

test("同じIDのダイアログをHTMXで差し替えても新しい本文だけを開く", () => {
    const { elements, fire } = workspace();
    const trigger = {
        dataset: { dialog: "record-reports" },
        closest(selector) { return selector.includes("[data-dialog]") ? this : null; }
    };
    for (const lifecycle of ["htmx:afterSettle", "htmx:historyRestore"]) {
        const box = { scrollTop: 80 };
        const panel = {
            showModal() { assert.ok(!this.open); this.open = true; },
            querySelector(selector) { return selector === ".modal-box" ? box : null; }
        };
        const page = { querySelector() { return null; } };
        elements.set("dashboard-page", page);
        elements.set(trigger.dataset.dialog, panel);
        fire(lifecycle, page);
        fire("click", trigger);
        assert.equal(panel.open, true);
        assert.equal(box.scrollTop, 0);
        box.scrollTop = 20;
        fire("click", trigger);
        assert.equal(box.scrollTop, 20);
    }
});

test("常設の予約一覧はかな・全半角を正規化し、該当なしからも検索解除できる", () => {
    const { fire } = workspace();
    const rows = ["カナ", "A"].map(textContent => ({ firstElementChild: { textContent } }));
    const empty = {};
    const list = {
        querySelectorAll(selector) { assert.equal(selector, "[data-reservation]"); return rows; },
        querySelector(selector) { assert.equal(selector, "[data-no-reservations]"); return empty; }
    };
    const input = {
        matches(selector) { return selector === "[data-find-reservation]"; },
        closest(selector) { assert.equal(selector, "[data-reservations]"); return list; }
    };
    for (const [query, hidden] of [["か な", [false, true]], ["ａ", [true, false]],
        ["なし", [true, true]], ["", [false, false]]]) {
        input.value = query;
        fire("input", input);
        assert.deepEqual(rows.map(row => row.hidden), hidden);
        assert.equal(empty.hidden, hidden.includes(false));
    }
});
