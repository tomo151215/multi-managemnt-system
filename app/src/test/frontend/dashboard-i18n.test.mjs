import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const source = file => readFileSync(new URL(`../../main/webapp/assets/js/i18n/${file}.js`, import.meta.url), "utf8");
const languages = ["ja", "en", "vi", "id", "ko", "ar", "zh"];
const names = ["translations", ...languages.slice(2), "common", "csv", "setup", "home", "navigation", "brand", "dialogs"];

function load(window) {
    for (const file of names) vm.runInNewContext(source(file), { window });
    return window.dashboardTranslations;
}

test("追加した5言語は英語の全キーを持ち、新しい共通文言は全訳で動的な値を保持する", () => {
    const dictionaries = load({});
    const keys = Object.keys(dictionaries.english);
    for (const lang of languages.slice(2)) {
        for (const key of keys) assert.ok(dictionaries[lang][key]?.trim(), lang + " / " + key);
    }
    const tokens = text => (text.match(/\{\d+\}/g) ?? []).sort();
    for (const [key, texts] of Object.entries(dictionaries.common)) {
        assert.equal(texts.length, 6, key);
        for (const text of texts) {
            assert.ok(text.trim(), key);
            assert.deepEqual(tokens(text), tokens(key), key);
        }
    }
});

test("言語選択後は起点にフォーカスを戻し、部分更新と履歴復元では変更イベントを再送しない", () => {
    const listeners = {};
    const roots = [];
    const events = [];
    const main = { querySelectorAll: () => [] };
    const fragment = { querySelectorAll: () => [] };
    const open = {
        addEventListener(type, fn) { listeners.open = fn; },
        focus() { this.focused = true; }
    };
    const dialog = {
        showModal() { this.open = true; },
        close() { this.open = false; listeners.close(); },
        querySelector() { return null; },
        addEventListener(type, fn) { listeners[type] = fn; }
    };
    const choices = languages.map(lang => ({
        dataset: { languageChoice: lang },
        addEventListener(type, fn) { listeners[lang] = fn; },
        setAttribute(name, value) { this[name] = value; }
    }));
    const node = { nodeValue: "ログイン", parentElement: { classList: { contains: () => false }, closest: () => null } };
    const document = {
        documentElement: { lang: "ja", querySelectorAll: () => [] },
        body: { addEventListener(type, fn) { listeners[type] = fn; } },
        createTreeWalker(root) {
            roots.push(root);
            let done = false;
            return { nextNode() { if (!done) { done = true; return node; } return null; } };
        },
        getElementById: id => ({ "main-content": main, "language-open": open, "language-dialog": dialog })[id],
        querySelectorAll: () => choices
    };
    const window = {
        dispatchEvent(event) { events.push(event.type); },
        addEventListener(type, fn) { listeners[type] = fn; }
    };
    load(window);
    let saved = "invalid";
    vm.runInNewContext(source("i18n"), {
        window, document, NodeFilter: { SHOW_TEXT: 4 },
        CustomEvent: class { constructor(type) { this.type = type; } },
        localStorage: { getItem() { return saved; }, setItem(key, value) { saved = value; } }
    });
    listeners["htmx:afterSwap"]({ target: fragment });
    listeners["htmx:historyRestore"]();
    assert.deepEqual(roots, [document.documentElement, fragment, main]);
    assert.deepEqual(events, []);
    listeners.open();
    assert.equal(dialog.open, true);
    listeners.en();
    assert.equal(dialog.open, false);
    assert.equal(open.focused, true);
    listeners.en();
    listeners["htmx:afterSwap"]({ target: fragment });
    assert.deepEqual(events, ["campus:languagechange"]);
    assert.equal(document.documentElement.lang, "en");
    assert.equal(roots.at(-1), fragment);
    const translate = window.dashboardI18n.translate;
    assert.equal(translate("3年"), "Year 3");
    assert.equal(translate("2行3列"), "Row 2, column 3");
    assert.equal(translate("進行中"), "Now");
    assert.equal(translate("次の予定"), "Next");
    assert.equal(translate("PDF出力には写真・記載日を入力して保存してください。"),
        "Complete and save the following fields before exporting the PDF. Photo, Resume date");
    assert.equal(translate("constructor"), "constructor");
    assert.equal(translate("  2026年度 "), "  Academic Year 2026 ");
    for (const language of ["ar", "zh", "vi", "ko", "id", "ja"]) {
        listeners[language]();
        assert.equal(document.documentElement.dir, language === "ar" ? "rtl" : "ltr");
        assert.equal(saved, language);
        assert.equal(choices.filter(choice => choice["aria-pressed"] === "true").length, 1);
        assert.equal(node.nodeValue, translate("ログイン"));
        assert.equal(node.nodeValue === "ログイン", language === "ja");
        assert.equal(translate("constructor"), "constructor");
        assert.match(translate("2026年度"), /2026/);
    }
    node.nodeValue = "パスワード";
    saved = "vi";
    listeners.pageshow({ persisted: true });
    assert.equal(node.nodeValue, "Mật khẩu");
});
