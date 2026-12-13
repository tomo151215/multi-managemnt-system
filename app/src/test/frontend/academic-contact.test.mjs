import test from "node:test";
import assert from "node:assert/strict";
import { composeUrl } from "../../main/webapp/assets/js/academic/contact.js";

test("§11.1 個別はTo、複数はBCCだけに渡し、本文に個人名を差し込まない", () => {
    const one = new URL(composeUrl(["a@example.invalid"], "生徒連絡", "A&B"));
    assert.equal(one.searchParams.get("to"), "a@example.invalid");
    assert.equal(one.searchParams.get("bcc"), null);
    const bulk = new URL(composeUrl(["a@example.invalid", "b@example.invalid"], "連絡", "共通\nA&B"));
    assert.equal(bulk.searchParams.get("to"), null);
    assert.equal(bulk.searchParams.get("bcc"), "a@example.invalid,b@example.invalid");
    assert.equal(bulk.searchParams.get("body"), "共通\nA&B");
});

test("§11.1 未選択・複数宛先を含む単一アドレスは拒否し、長文のURLは作成しない", () => {
    assert.throws(() => composeUrl([], "", ""));
    assert.throws(() => composeUrl(["one@invalid,two@invalid"], "", ""));
    assert.equal(composeUrl(["a@example.invalid"], "", "長".repeat(500)), null);
});

test("§11.1 BCC作成はエンコード済みURLが4,000文字まで", () => {
    const list = ["a@example.invalid", "b@example.invalid"];
    const prefix = composeUrl(list, "連絡", "");
    const body = "x".repeat(4000 - prefix.length);
    assert.equal(composeUrl(list, "連絡", body).length, 4000);
    assert.equal(composeUrl(list, "連絡", body + "x"), null);
});
