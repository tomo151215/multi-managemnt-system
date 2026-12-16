import test from "node:test";
import assert from "node:assert/strict";
import vm from "node:vm";
import { readFileSync } from "node:fs";

test("出席PDFの学校連絡事項は2,000文字かつ40行まで。超過時も文面を保持し、訂正で解除する", () => {
    const handlers = {};
    const note = {
        name: "note", value: "",
        setCustomValidity(message) { this.message = message; },
        setAttribute(key, value) { this[key] = value; }
    };
    const help = { textContent: "学校連絡事項は2,000文字以内、40行以内で入力してください。" };
    note.form = {
        elements: { note, through: {}, from: { value: "2026-04-01" } },
        matches: selector => selector === "[data-attendance-report]",
        querySelector: selector => selector === "#attendance-note-limit" ? help : null
    };
    const document = {
        addEventListener(type, handler) { handlers[type] = handler; },
        querySelectorAll: selector => note.form.matches(selector) ? [note.form] : []
    };
    const script = new URL("../../main/webapp/assets/js/academic/learning.js", import.meta.url);
    vm.runInNewContext(readFileSync(script, "utf8"), { document, window: { addEventListener() {} } });
    for (const [value, invalid] of [["\n".repeat(40), true], ["\n".repeat(39), false],
            ["𠮷".repeat(1000) + "末", true], ["𠮷".repeat(1000), false], ["", false]]) {
        note.value = value;
        handlers.input({ target: note });
        assert.equal(note.message, invalid ? help.textContent : "");
        assert.equal(note["aria-invalid"], String(invalid));
        assert.equal(note.value, value);
    }
});
