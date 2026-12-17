import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const script = name => readFileSync(new URL("../../main/webapp/assets/js/" + name + ".js", import.meta.url), "utf8");

function events() {
    const listeners = new Map();
    return {
        addEventListener(name, callback) { listeners.set(name, callback); },
        fire(name, event) { listeners.get(name)(event); }
    };
}

function node(textContent = "") {
    const attrs = new Map();
    return {
        textContent, attrs, dataset: {},
        setAttribute(key, value) { attrs.set(key, value); },
        removeAttribute(key) { attrs.delete(key); },
        toggleAttribute(key, present) { if (present) attrs.set(key, ""); else attrs.delete(key); }
    };
}

test("学校設定・生徒要録は独立して選択され、言語・タブ・履歴とパンくずが同期する", () => {
    const window = events();
    const links = ["home", "academic", "settings"].map(menuKey => ({...node(), dataset: {menuKey}}));
    const section = node("学校設定");
    const parent = node();
    const current = node();
    const primary = node("教育課程・評価");
    let secondary = node("所属・履修管理");
    const page = {
        dataset: { activeMenu: "settings", pageTitle: "所属・履修管理" },
        querySelector(selector) {
            if (selector === "[data-trail-section]") return section;
            if (selector === "[data-trail-tab]") return parent;
            if (selector === "[data-trail-leaf]") return current;
            if (selector === "nav.tabs .tab-active") return primary;
            return secondary;
        }
    };
    const document = {
        body: events(),
        querySelectorAll: () => links,
        getElementById(id) { return id === "dashboard-page" ? page : id === "navigation-error" ? null : node(); }
    };
    vm.runInNewContext(script("dashboard/navigation"), { document, window, clearTimeout });
    const selected = () => links.filter(link => link.attrs.has("aria-current")).map(link => link.dataset.menuKey);
    assert.deepEqual(selected(), ["settings"]);
    assert.equal(parent.textContent, "教育課程・評価");
    assert.equal(current.textContent, "所属・履修管理");
    secondary.textContent = "Enrollment";
    window.fire("campus:languagechange");
    assert.equal(current.textContent, "Enrollment");
    secondary = null;
    primary.textContent = "アカウント";
    document.body.fire("htmx:afterSettle");
    assert.equal(parent.hidden, true);
    assert.equal(current.textContent, "アカウント");
    page.dataset.activeMenu = "academic";
    section.textContent = primary.textContent = "生徒要録";
    document.body.fire("htmx:historyRestore");
    assert.deepEqual(selected(), ["academic"]);
    assert.equal(current.hidden, true);
    assert.equal(section.attrs.get("aria-current"), "page");
});

test("CSV取り込みの後処理はテキストノードを無視し、離脱前に確認内容を消去する", () => {
    class Element {}
    const input = {value: "payload"};
    const root = Object.assign(new Element(), {
        matches: () => true,
        querySelectorAll: () => [input],
        replaceChildren() { this.empty = true; }
    });
    const document = { ...events(), body: root, querySelector: () => null };
    const window = events();
    vm.runInNewContext(script("settings/student-csv"), { document, window, Element });
    document.fire("htmx:beforeCleanupElement", { detail: { elt: { nodeType: 3 } } });
    assert.equal(input.value, "payload");
    window.fire("pagehide");
    assert.equal(input.value, "");
    assert.equal(root.empty, true);
});
