"use strict";

function unavailable(photo) {
    if (!photo?.matches?.("[data-resume-photo]")) return;
    photo.hidden = true;
    photo.nextElementSibling.hidden = false;
}
document.addEventListener("error", event => unavailable(event.target), true);
document.querySelectorAll?.("[data-resume-photo]").forEach(photo => {
    if (photo.complete && !photo.naturalWidth) unavailable(photo);
});

// multipart の転送前にサイズ超過を知らせ、本文や経歴を入力し直さずに選び直せるようにする。
document.addEventListener("change", event => {
    const input = event.target;
    if (input.id !== "resume-photo") return;
    const file = input.files[0];
    const error = document.getElementById("resume-photo-error");
    error.hidden = !file || file.size <= 5 * 1024 * 1024;
    input.setCustomValidity(error.hidden ? "" : error.textContent);
    input.setAttribute("aria-invalid", String(!error.hidden));
    input.form.querySelector("[data-clear-photo]").hidden = !file;
});

// Tomcatのmultipartの項目数が経歴行数に依存しないようにする。IDと版は文字列のまま保持する。
document.addEventListener("formdata", event => {
    if (!event.target.hasAttribute("data-resume-form")) return;
    const data = event.formData;
    const keys = ["entryId", "entryVersion", "entryKind", "entryYear", "entryMonth", "entryText"];
    const columns = keys.map(key => data.getAll(key));
    const removed = new Set(data.getAll("remove"));
    const rows = columns[0].map((id, index) => [
        ...columns.map(column => column[index]), removed.has(id)
    ]);
    data.set("entriesJson", JSON.stringify(rows));
    for (const key of [...keys, "remove"]) data.delete(key);
}, true);

// 最後の未登録行を複製し、入力内容や登録済みのIDを次の行に引き継がない。
document.addEventListener("click", event => {
    if (event.target.closest("[data-clear-photo]")) {
        const photo = document.getElementById("resume-photo");
        photo.value = "";
        photo.dispatchEvent(new Event("change", {bubbles: true}));
        photo.focus();
        return;
    }
    if (!event.target.closest("[data-add-entry]")) return;
    const entries = document.getElementById("resume-entries");
    const row = entries.lastElementChild.cloneNode(true);
    row.querySelector("select").selectedIndex = 0;
    for (const input of row.querySelectorAll("input[type=number], textarea")) input.value = "";
    entries.append(row);
    row.querySelector("select").focus();
});
