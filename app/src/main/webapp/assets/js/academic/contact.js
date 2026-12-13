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

function recipients() {
    return Array.from(document.querySelectorAll("[data-contact-recipient]"))
        .filter(field => field.type === "hidden" || field.checked)
        .map(field => field.value.trim());
}

function update(panel) {
    const list = recipients();
    const count = panel.querySelector("[data-contact-count]");
    if (count) count.textContent = list.length + "人選択中";
    panel.querySelector("[data-contact-label]").textContent = list.length > 1 ? "宛先（BCC）" : "宛先";
    panel.querySelector("#contact-addresses").value = list.join(", ");
    panel.querySelector("[data-contact-status]").textContent = "";
    panel.querySelector("[data-contact-individual]").replaceChildren();
}

function compose(panel, status) {
    update(panel);
    const list = recipients();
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
        link.textContent = address + (single ? " に個別作成" : " に個別作成（件名・本文はコピーしてください）");
        panel.querySelector("[data-contact-individual]").append(link);
    }
}

if (typeof document !== "undefined") {
    document.addEventListener("input", event => {
        if (event.target.matches("[data-contact-recipient], #contact-subject, #contact-body")) {
            update(document.querySelector("[data-contact]"));
        }
    });
    document.addEventListener("click", async event => {
        const panel = event.target.closest("[data-contact]");
        if (!panel) return;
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
    });
}
