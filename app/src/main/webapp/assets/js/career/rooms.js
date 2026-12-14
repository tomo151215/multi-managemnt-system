(() => {
    const active = new WeakMap();

    // A time or venue edit immediately invalidates both the selection and any in-flight response.
    async function refresh(form) {
        active.get(form)?.abort();
        const controller = new AbortController();
        active.set(form, controller);
        const { venue, starts, ends, step } = form.elements;
        const chooser = form.querySelector("[data-room-chooser]");
        const status = chooser.querySelector("[role=status]");
        const list = chooser.querySelector(".room-options");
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
        const current = form.dataset.currentRoom;
        const unchanged = current && starts.valueAsNumber === Date.parse(starts.defaultValue + "Z")
            && ends.valueAsNumber === Date.parse(ends.defaultValue + "Z");
        function add(room, name, description) {
            const label = document.createElement("label");
            const input = document.createElement("input");
            input.type = "radio";
            input.name = "room";
            input.className = "radio radio-sm radio-primary";
            input.value = room;
            input.required = true;
            input.checked = Boolean(unchanged && String(room) === current);
            if (input.checked) save.disabled = false;
            const title = document.createElement("strong");
            const time = document.createElement("small");
            title.textContent = name;
            time.textContent = description;
            label.append(input, title, time);
            list.append(label);
        }
        status.textContent = "空き教室を確認中…";
        try {
            const query = new URLSearchParams({ step: step.value, starts: start, ends: end });
            const res = await fetch(form.dataset.availability + "?" + query, {
                cache: "no-store", signal: controller.signal
            });
            if (controller.signal.aborted) return;
            if (res.status === 400) {
                if (unchanged) {
                    add(current, form.querySelector("[data-current-name]").textContent, "現在の予約を維持");
                    status.textContent = "この時間帯の新規予約はできません。";
                } else {
                    status.textContent = "同じ平日で、これから始まる時間帯を1分単位で指定してください。";
                }
                return;
            }
            if (!res.ok) throw new Error();
            const rooms = await res.json();
            if (controller.signal.aborted) return;
            if (!rooms.length) {
                status.textContent = "この時間帯に予約できる教室はありません。開校日・時間を確認し、日時を変更してください。";
                return;
            }
            status.textContent = start.slice(11, 16) + " 〜 " + end.slice(11, 16) + " の予約が可能な教室は"
                + rooms.length + "件です。前後5分の間隔を確保しています。";
            for (const room of rooms) {
                add(room.room, room.name, "空き " + room.start + " 〜 " + room.end);
            }
        } catch {
            if (!controller.signal.aborted) status.textContent = "空き状況を取得できませんでした。もう一度確認してください。";
        }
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
