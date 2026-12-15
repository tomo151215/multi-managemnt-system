(() => {
    function refresh(form) {
        const { venue, starts, ends } = form.elements;
        const chooser = form.querySelector("[data-room-chooser]");
        const status = chooser.querySelector("[role=status]");
        const list = chooser.querySelector(".room-options");
        htmx.trigger(list, "htmx:abort");
        const save = form.querySelector("[value=step]");
        const retry = form.querySelector("[data-refresh-rooms]");
        const start = starts.value, end = ends.value;
        chooser.hidden = venue.value !== "SCHOOL";
        list.replaceChildren();
        save.disabled = false;
        save.textContent = "予定を保存";
        if (chooser.hidden) return;
        retry.hidden = !start || !end;
        if (retry.hidden) {
            status.textContent = "開始・終了日時を入れると空き教室が表示されます。日時未定の間は予約せずに保存できます。";
            return;
        }
        save.textContent = "教室を予約して保存";
        save.disabled = true;
        status.textContent = "空き教室を確認中…";
        htmx.trigger(list, "rooms");
    }

    document.addEventListener("htmx:beforeOnLoad", e => {
        const list = e.target;
        if (!list.matches(".room-options") || e.detail.xhr.status === 200) return;
        e.preventDefault();
        const form = list.closest("form");
        const status = form.querySelector("[data-room-chooser] [role=status]");
        const { starts, ends } = form.elements;
        if (e.detail.xhr.status !== 400) {
            status.textContent = "空き状況を取得できませんでした。もう一度確認してください。";
            return;
        }
        if (!form.dataset.currentRoom || starts.valueAsNumber !== Date.parse(starts.defaultValue + "Z")
                || ends.valueAsNumber !== Date.parse(ends.defaultValue + "Z")) {
            status.textContent = "同じ平日で、これから始まる時間帯を1分単位で指定してください。";
            return;
        }
        const current = document.createElement("input");
        current.type = "hidden";
        current.name = "room";
        current.value = form.dataset.currentRoom;
        list.append(current);
        form.querySelector("[value=step]").disabled = false;
        status.textContent = "この時間帯の新規予約はできません。現在の予約を維持します。";
    });

    document.addEventListener("htmx:afterSwap", e => {
        const list = e.detail.target;
        // 履歴の復元では差し替え先が指定されない。
        if (!list?.matches(".room-options")) return;
        const form = list.closest("form");
        const { starts, ends } = form.elements;
        const rooms = list.querySelectorAll("input[name=room]");
        const status = form.querySelector("[data-room-chooser] [role=status]");
        status.textContent = !rooms.length ? "予約できる教室がありません。開校日・時間を確認してください。"
            : starts.value.slice(11, 16) + " 〜 " + ends.value.slice(11, 16) + " に予約できる教室は"
              + rooms.length + "件です。前後5分の間隔を確保しています。";
        if (starts.valueAsNumber !== Date.parse(starts.defaultValue + "Z")
                || ends.valueAsNumber !== Date.parse(ends.defaultValue + "Z")) return;
        for (const room of rooms) {
            if (room.value !== form.dataset.currentRoom) continue;
            room.checked = true;
            form.querySelector("[value=step]").disabled = false;
        }
    });

    for (const event of ["htmx:sendError", "htmx:timeout"]) {
        document.addEventListener(event, e => {
            if (!e.target.matches(".room-options")) return;
            e.target.closest("[data-room-chooser]").querySelector("[role=status]").textContent =
                "空き状況を取得できませんでした。もう一度確認してください。";
        });
    }

    function setKind(form) {
        const other = form.elements.kind.value === "OTHER";
        form.querySelector("[data-other-kind]").hidden = !other;
        form.elements.other.required = other;
    }

    document.addEventListener("click", e => {
        const opener = e.target.closest("[data-dialog]");
        const form = opener && document.getElementById(opener.dataset.dialog)?.querySelector("form[data-availability]");
        if (form) {
            setKind(form);
            refresh(form);
        }
        const button = e.target.closest("[data-refresh-rooms]");
        if (button) refresh(button.form);
    });
    document.addEventListener("input", e => {
        const field = e.target;
        if (!field.form?.hasAttribute("data-availability")) return;
        if (field.name === "kind") setKind(field.form);
        if (field.name === "room") field.form.querySelector("[value=step]").disabled = false;
        if (["venue", "starts", "ends"].includes(field.name)) refresh(field.form);
    });
    document.addEventListener("htmx:beforeOnLoad", e => {
        if (!e.target.matches("form[data-availability]") || e.detail.xhr.status !== 422) return;
        e.preventDefault();
        const message = e.target.querySelector("[data-step-error]");
        message.hidden = false;
        message.textContent = e.detail.xhr.responseText;
        message.scrollIntoView({ block: "nearest" });
        refresh(e.target);
    });
})();
