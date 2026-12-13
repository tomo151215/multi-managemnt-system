import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const i18n = readFileSync(new URL("../../main/webapp/assets/js/i18n/i18n.js", import.meta.url), "utf8");

test("HTMXの部分更新と履歴復元では天気用の言語変更イベントを再送しない", () => {
    const listeners = {};
    const roots = [];
    const events = [];
    const main = { querySelectorAll: () => [] };
    const fragment = { querySelectorAll: () => [] };
    const en = {
        dataset: { languageChoice: "en" },
        addEventListener(type, fn) { listeners[type] = fn; },
        setAttribute() {}, closest() { return null; }
    };
    const document = {
        documentElement: { lang: "ja", querySelectorAll: () => [] },
        body: { addEventListener(type, fn) { listeners[type] = fn; } },
        createTreeWalker(root) { roots.push(root); return { nextNode() { return null; } }; },
        getElementById: id => id === "main-content" ? main : null,
        querySelector: () => null,
        querySelectorAll: () => [en]
    };
    const window = {
        dashboardTranslations: { english: {}, japanese: {}, placeholders: {} },
        dispatchEvent(event) { events.push(event.type); },
        addEventListener() {}
    };
    vm.runInNewContext(i18n, {
        window, document, NodeFilter: { SHOW_TEXT: 4 },
        CustomEvent: class { constructor(type) { this.type = type; } },
        localStorage: { getItem() { return "ja"; }, setItem() {} }
    });
    listeners["htmx:afterSwap"]({ target: fragment });
    listeners["htmx:historyRestore"]();
    assert.deepEqual(roots, [document.documentElement, fragment, main]);
    assert.deepEqual(events, []);
    listeners.click();
    listeners.click();
    listeners["htmx:afterSwap"]({ target: fragment });
    assert.deepEqual(events, ["campus:languagechange"]);
    assert.equal(document.documentElement.lang, "en");
    assert.equal(roots.at(-1), fragment);
});
