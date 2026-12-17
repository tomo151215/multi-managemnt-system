// 要件 11.1。Gmail の作成画面に渡すだけで、フォーム送信・文面の保存は行わない。
const MAX_URL_LENGTH = 4000;

export function composeUrl(addresses, subject, body) {
    if (!addresses.length || addresses.some(address => !/^[^\s@,;<>]+@[^\s@,;<>]+$/u.test(address))) {
        throw new Error("宛先を選択し、登録されたメールアドレスを確認してください。");
    }
    const url = new URL("https://mail.google.com/mail/");
    url.searchParams.set("view", "cm");
    url.searchParams.set("fs", "1");
    url.searchParams.set(addresses.length > 1 ? "bcc" : "to", addresses.join(","));
    url.searchParams.set("su", subject);
    url.searchParams.set("body", body);
    return url.href.length <= MAX_URL_LENGTH ? url.href : null;
}

function clearFeedback(panel) {
    panel.querySelector("[data-contact-status]").textContent = "";
    panel.querySelector("[data-contact-individual]").replaceChildren();
}

function update(panel) {
    const fields = [...panel.closest(".student-info-page").querySelectorAll(
        "[data-contact-recipient]:checked, input[type=hidden][data-contact-recipient]"
    )];
    const count = panel.querySelector("[data-contact-count]");
    if (count) {
        count.textContent = fields.length;
        panel.querySelector('[data-dialog="student-contact"]').disabled = fields.length === 0;
        panel.querySelector("[data-contact-hint]").hidden = fields.length > 0;
        panel.querySelector("[data-bcc-guide]").hidden = fields.length < 2;
        panel.querySelector("[data-contact-names]").replaceChildren(...fields.map(field => {
            const item = document.createElement("li");
            item.textContent = field.dataset.recipientName;
            return item;
        }));
        const review = panel.closest(".student-info-page").querySelector("[data-review-recipients]");
        review.hidden = fields.length === 0;
        review.querySelector("[data-review-count]").textContent = fields.length;
    }
    panel.querySelector("[data-contact-bcc]").hidden = fields.length < 2;
    const list = fields.map(field => field.value.trim());
    panel.querySelector("#contact-addresses").value = list.join(", ");
    panel.querySelector("[data-open-gmail]").disabled = !fields.length;
    panel.querySelector('[data-copy-contact="contact-addresses"]').disabled = !fields.length;
    clearFeedback(panel);
    return list;
}

function compose(panel, status) {
    const list = update(panel);
    const subject = panel.querySelector("#contact-subject").value;
    const body = panel.querySelector("#contact-body").value;
    const url = composeUrl(list, subject, body);
    if (url) {
        window.open(url, "_blank", "noopener,noreferrer");
        return;
    }
    status.textContent = "URLが長いため一括作成を中止しました。個別に作成するか、本文を短くしてください。";
    for (const address of list) {
        const single = composeUrl([address], subject, body);
        const link = document.createElement("a");
        link.className = "link wrap-anywhere";
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        link.href = single || composeUrl([address], "", "");
        const label = document.createElement("span");
        label.textContent = single ? "個別作成" : "個別作成（件名・本文はコピーしてください）";
        link.append(address, "　", label);
        panel.querySelector("[data-contact-individual]").append(link);
    }
}

if (typeof document !== "undefined") {
    function syncRecipients() {
        const panel = document.querySelector("[data-contact]");
        if (panel) update(panel);
    }
    window.addEventListener("pageshow", syncRecipients);
    document.addEventListener("htmx:historyRestore", syncRecipients);
    document.addEventListener("htmx:afterSettle", ({ target }) => {
        if (target.id === "dashboard-page") syncRecipients();
    });
    document.addEventListener("input", event => {
        if (event.target.matches("[data-contact-recipient]")) syncRecipients();
        if (event.target.matches("#contact-subject, #contact-body")) clearFeedback(event.target.closest("[data-contact]"));
    });
    document.addEventListener("click", async event => {
        if (event.target.closest('[data-dialog="student-contact"]')) {
            syncRecipients();
            return;
        }
        const panel = event.target.closest("[data-contact]");
        if (!panel || !event.target.matches("[data-open-gmail], [data-copy-contact]")) return;
        const status = panel.querySelector("[data-contact-status]");
        if (event.target.hasAttribute("data-open-gmail")) {
            try {
                compose(panel, status);
            } catch (error) {
                status.textContent = error.message;
            }
        } else if (event.target.dataset.copyContact) {
            const field = document.getElementById(event.target.dataset.copyContact);
            try {
                await navigator.clipboard.writeText(field.value);
                status.textContent = "コピーしました。";
            } catch {
                field.select();
                status.textContent = "自動コピーできませんでした。選択された内容を手動でコピーしてください。";
            }
        }
        window.dashboardI18n?.applyTo(panel);
    });
}
