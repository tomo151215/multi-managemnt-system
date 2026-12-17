import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const i18n = readFileSync(new URL("../../main/webapp/assets/js/i18n/i18n.js", import.meta.url), "utf8");
const translations = readFileSync(new URL("../../main/webapp/assets/js/i18n/translations.js", import.meta.url), "utf8");

test("言語選択後は開閉ボタンへ戻り、部分更新と履歴復元では言語変更イベントを再送しない", () => {
    const listeners = {};
    const roots = [];
    const events = [];
    const main = { querySelectorAll: () => [] };
    const fragment = { querySelectorAll: () => [] };
    const dropdown = {
        open: true,
        querySelector(selector) {
            assert.equal(selector, "summary");
            return { focus: () => { this.focused = true; } };
        }
    };
    const en = {
        dataset: { languageChoice: "en" },
        addEventListener(type, fn) { listeners[type] = fn; },
        setAttribute() {}, closest() { return dropdown; }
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
        dispatchEvent(event) { events.push(event.type); },
        addEventListener() {}
    };
    vm.runInNewContext(translations, { window });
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
    assert.equal(dropdown.open, false);
    assert.equal(dropdown.focused, true);
    dropdown.open = true;
    dropdown.focused = false;
    listeners.click();
    assert.equal(dropdown.open, false);
    assert.equal(dropdown.focused, true);
    listeners["htmx:afterSwap"]({ target: fragment });
    assert.deepEqual(events, ["campus:languagechange"]);
    assert.equal(document.documentElement.lang, "en");
    assert.equal(roots.at(-1), fragment);
    const translate = window.dashboardI18n.translate;
    assert.equal(translate("進行中"), "Now");
    assert.equal(translate("次の予定"), "Next");
    assert.equal(translate("PDF出力には写真・記載日を入力して保存してください。"),
        "Complete and save the following fields before exporting the PDF. Photo, Resume date");
    assert.equal(translate("constructor"), "constructor");
    assert.equal(translate("  2026年度 "), "  Academic Year 2026 ");
});
