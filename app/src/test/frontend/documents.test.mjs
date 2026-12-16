import test from "node:test";
import assert from "node:assert/strict";
import vm from "node:vm";
import { readFileSync } from "node:fs";

test("履歴書の写真は5MiBまで保存でき、超過時も選択を解除して下書きを続けられる", () => {
    const handlers = {};
    const clear = {};
    const error = { textContent: "容量超過" };
    const photo = {
        id: "resume-photo", files: [{ size: 5 * 1024 * 1024 }],
        form: { querySelector: () => clear },
        setCustomValidity(message) { this.message = message; },
        setAttribute(key, value) { this[key] = value; },
        set value(value) { assert.equal(value, ""); this.files = []; },
        dispatchEvent(event) { handlers[event.type]({ target: this }); },
        focus() { this.focused = true; }
    };
    const document = {
        addEventListener(type, handler) { handlers[type] = handler; },
        getElementById(id) { return id === photo.id ? photo : error; }
    };
    const script = new URL("../../main/webapp/assets/js/documents/forms.js", import.meta.url);
    vm.runInNewContext(readFileSync(script, "utf8"), { document, Event });
    handlers.change({ target: photo });
    assert.equal(photo.message, "");
    photo.files[0].size++;
    handlers.change({ target: photo });
    assert.equal(photo.message, error.textContent);
    assert.equal(photo["aria-invalid"], "true");
    assert.equal(clear.hidden, false);
    handlers.click({ target: { closest: selector => selector === "[data-clear-photo]" } });
    assert.equal(photo.message, "");
    assert.equal(photo["aria-invalid"], "false");
    assert.equal(clear.hidden, true);
    assert.equal(photo.focused, true);
});

test("履歴書の経歴を1パートにまとめ、写真、CSRF、表示順、削除指定を維持する", async () => {
    const handlers = new Map();
    globalThis.document = { addEventListener: (event, callback) => handlers.set(event, callback) };
    try {
        await import("../../main/webapp/assets/js/documents/forms.js");
        const data = new FormData();
        data.set("csrfToken", "token");
        data.set("photo", new Blob(["fixture"], {type: "image/jpeg"}), "photo.jpg");
        for (let i = 0; i < 12; i++) {
            data.append("entryId", String(9007199254740993n + BigInt(i)));
            data.append("entryVersion", "3");
            data.append("entryKind", "WORK");
            data.append("entryYear", "");
            data.append("entryMonth", "6");
            data.append("entryText", "経歴" + i);
        }
        data.append("remove", "9007199254740993");
        handlers.get("formdata")({target: {hasAttribute: key => key === "data-resume-form"}, formData: data});
        assert.deepEqual([...data.keys()], ["csrfToken", "photo", "entriesJson"]);
        assert.equal(data.get("photo").name, "photo.jpg");
        const rows = JSON.parse(data.get("entriesJson"));
        assert.equal(rows.length, 12);
        assert.deepEqual(rows[0], ["9007199254740993", "3", "WORK", "", "6", "経歴0", true]);
        assert.equal(rows.at(-1)[5], "経歴11");
        assert.equal(rows.at(-1)[6], false);
    } finally {
        delete globalThis.document;
    }
});
