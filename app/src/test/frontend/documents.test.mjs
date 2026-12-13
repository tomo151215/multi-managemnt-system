import test from "node:test";
import assert from "node:assert/strict";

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
