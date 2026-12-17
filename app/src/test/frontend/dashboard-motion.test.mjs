import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";

function run(script, globals) {
    const file = new URL(`../../main/webapp/assets/js/dashboard/${script}.js`, import.meta.url);
    runInNewContext(readFileSync(file, "utf8"), globals);
}

function emit(target, type, detail = {}) {
    const event = new CustomEvent(type, { detail, cancelable: true });
    target.dispatchEvent(event);
    return event;
}

function scene(parent = null) {
    return {
        parent,
        isConnected: true,
        matches: selector => selector === ".scene",
        contains(node) { return this === node || (node.parent && this.contains(node.parent)); },
        querySelectorAll() { return this.children ?? []; }
    };
}

function fixture() {
    const document = Object.assign(new EventTarget(), {
        isConnected: true, contains: () => true, querySelectorAll: () => []
    });
    const window = new EventTarget();
    const motion = Object.assign(new EventTarget(), { matches: true });
    const gsap = { context(setup) { return { revert: setup() }; } };
    window.gsap = gsap;
    run("motion", { document, window, queueMicrotask, gsap, matchMedia: () => motion });
    const log = [];
    window.dashboardMotion(".scene", root => {
        log.push("start " + root.id);
        return () => log.push("stop " + root.id);
    });
    const load = elt => emit(document, "htmx:load", { elt });
    return { document, window, motion, log, load };
}

test("nested scenes mount once, even on duplicate HTMX loads and history restoration", () => {
    const { document, log, load } = fixture();
    const parent = { ...scene(), id: "parent" };
    const child = { ...scene(parent), id: "child" };
    parent.children = [child];
    document.querySelectorAll = () => [parent, child];
    load(parent);
    assert.deepEqual(log, ["start parent", "start child"]);
    load(child);
    emit(document, "htmx:historyRestore");
    emit(document, "htmx:beforeCleanupElement");
    assert.deepEqual(log, ["start parent", "start child", "stop parent", "stop child"]);
});

test("saving partial history keeps the shell active and restores only surviving scenes", async () => {
    const { document, log, load } = fixture();
    const shell = { ...scene(), id: "shell" };
    const panel = { ...scene(shell), id: "panel" };
    const child = { ...scene(panel), id: "old" };
    load(shell);
    load(panel);
    load(child);
    emit(document, "htmx:beforeHistorySave", { historyElt: panel });
    child.isConnected = false;
    await Promise.resolve();
    load({ ...scene(panel), id: "new" });
    assert.deepEqual(log, [
        "start shell", "start panel", "start old", "stop panel", "stop old", "start panel", "start new"
    ]);
});

test("reduced motion and page lifecycle release contexts and skip detached loads", () => {
    const { document, window, motion, log, load } = fixture();
    const root = { ...scene(), id: "card" };
    document.querySelectorAll = () => [root];
    load(root);
    motion.matches = false;
    emit(motion, "change");
    load(root);
    emit(window, "pageshow");
    motion.matches = true;
    emit(motion, "change");
    emit(window, "pagehide");
    emit(window, "pageshow");
    load({ ...scene(), isConnected: false });
    assert.deepEqual(log, ["start card", "stop card", "start card", "stop card", "start card"]);
});

test("restoration invalidates the previous request and cancels delayed loading", () => {
    const loading = { hidden: true };
    const main = { setAttribute(name, value) { this[name] = value; } };
    const document = {
        body: new EventTarget(),
        getElementById: id => ({ "main-content": main, "dashboard-loading": loading })[id]
    };
    const window = new EventTarget();
    let timer;
    run("navigation", {
        document, window,
        setTimeout(callback) { timer = callback; return callback; },
        clearTimeout(callback) { if (callback === timer) timer = null; }
    });
    const elt = new EventTarget();
    const target = { id: "dashboard-page", isConnected: true, closest: () => main };
    const xhr = new EventTarget();
    emit(document.body, "htmx:beforeSend", { xhr, target, elt });
    assert.equal(main["aria-busy"], "true");
    emit(document.body, "htmx:historyRestore");
    assert.equal(timer, null);
    assert.equal(main["aria-busy"], "false");
    assert.equal(emit(elt, "htmx:beforeOnLoad", { xhr }).defaultPrevented, true);

    const next = new EventTarget();
    emit(document.body, "htmx:beforeSend", { xhr: next, target, elt });
    emit(xhr, "loadend");
    timer();
    assert.equal(loading.hidden, false);
    emit(window, "pagehide");
    assert.equal(loading.hidden, true);
    assert.equal(main["aria-busy"], "false");
});

test("wordmark hover reuses one timeline and releases the pointer handler on context cleanup", () => {
    const mark = Object.assign(new EventTarget(), {
        getAttribute(name) { return name === "aria-label" ? "PANOPTICON" : null; },
        querySelectorAll() { return []; },
        replaceChildren(...children) { this.children = children; }
    });
    const document = {
        createElement() { return { dataset: {}, setAttribute() {}, append() {} }; }
    };
    let plays = 0;
    let cleanup;
    const timeline = {
        to() { return this; }, fromTo() { return this; },
        isActive() { return false; }, restart() { plays++; }
    };
    const gsap = { timeline: () => timeline };
    const window = { dashboardMotion(selector, setup) {
        assert.equal(selector, '[data-animate="wordmark"]');
        cleanup = setup(mark);
    }};
    run("../common/wordmark", { window, document, gsap });
    assert.equal(mark.children.filter(cell => cell.className === "mark-cell").length, 10);
    mark.dispatchEvent(Object.assign(new Event("pointerenter"), { pointerType: "touch" }));
    assert.equal(plays, 0);
    emit(mark, "pointerenter");
    emit(mark, "pointerenter");
    assert.equal(plays, 2);
    cleanup();
    emit(mark, "pointerenter");
    assert.equal(plays, 2);
    assert.equal(mark.textContent, "PANOPTICON");
});
