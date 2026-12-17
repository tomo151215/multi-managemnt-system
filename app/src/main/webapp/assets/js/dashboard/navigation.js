(function () {
    "use strict";
    if (window.dashboardNavigationInitialized) return;
    window.dashboardNavigationInitialized = true;
    let currentRequest = null;
    const loading = document.getElementById("dashboard-loading");
    const pending = new Set();
    let delay;

    // 本文やその一部を更新中もスクロール位置と操作を保つ。差し替えや中断時は XHR 側で必ず解放する。
    document.body.addEventListener("htmx:beforeSend", ({ detail: { target, elt, xhr } }) => {
        if (!target?.closest("#main-content")) return;
        if (target.id === "dashboard-page") {
            // 別メニューは前の通信を待たずに取得する。古い応答は履歴も本文も変更しない。
            currentRequest = xhr;
            clearError();
            busy(true);
            const ignoreStale = event => {
                if (event.detail.xhr === xhr && (xhr !== currentRequest || !target.isConnected)) {
                    event.preventDefault();
                }
            };
            elt.addEventListener("htmx:beforeOnLoad", ignoreStale);
            xhr.addEventListener("loadend", () => elt.removeEventListener("htmx:beforeOnLoad", ignoreStale), {once:true});
            pending.clear();
            clearTimeout(delay);
        }
        if (!pending.size) delay = setTimeout(() => { loading.hidden = false; }, 180);
        pending.add(xhr);
        xhr.addEventListener("loadend", () => {
            if (currentRequest === xhr) {
                currentRequest = null;
                busy(false);
            }
            if (!pending.delete(xhr) || pending.size) return;
            clearTimeout(delay);
            loading.hidden = true;
        }, { once: true });
    });

    // 復元後に古い通信のエラーや遅延表示が現れないようにする。
    function resetRequests() {
        currentRequest = null;
        pending.clear();
        clearTimeout(delay);
        loading.hidden = true;
        busy(false);
    }

    function isMenu(event) {
        const element = event.detail.elt;
        return element instanceof Element && element.closest("#dashboard-menu") !== null;
    }
    function busy(value) {
        const main = document.getElementById("main-content");
        if (main) main.setAttribute("aria-busy", String(value));
    }
    function clearError() {
        const error = document.getElementById("navigation-error");
        if (error) error.remove();
    }
    function error(message, source) {
        clearError();
        const main = document.getElementById("main-content");
        if (!main) return;
        const box = document.createElement("div");
        box.id = "navigation-error";
        box.className = "alert alert-error alert-soft mb-4";
        box.setAttribute("role", "alert");
        box.textContent = window.dashboardI18n
            ? window.dashboardI18n.translate(message)
            : message;
        // モーダル表示中は背後の本文を操作・読み上げできない。入力を残したままその場で知らせる。
        const dialog = source?.closest("dialog[open]");
        const body = dialog?.querySelector(".dialog-body");
        if (body) {
            body.prepend(box);
            dialog.querySelector(".modal-box").scrollTop = 0;
            dialog.addEventListener("close", () => box.remove(), { once: true });
        } else {
            main.prepend(box);
            main.scrollTop = 0;
        }
    }
    function sync(focus) {
        const page = document.getElementById("dashboard-page");
        if (!page) return;
        document.title = window.dashboardI18n?.translate(page.dataset.pageTitle) ?? page.dataset.pageTitle;
        const links = Array.from(document.querySelectorAll("#dashboard-menu a[data-menu-key]"));
        const key = ["academic","settings"].includes(page.dataset.activeMenu) ? "home" : page.dataset.activeMenu;
        const tab = page.dataset.activeMenu === "settings" ? "settings" :
            page.dataset.activeMenu === "academic" ? "students" : page.dataset.activeTab;
        const group = links.filter(link => link.dataset.menuKey === key);
        const selected = group.find(link => link.dataset.tab === tab) ?? group[0];
        links.forEach(link => link.removeAttribute("data-selected-page"));
        if (selected) {
            selected.setAttribute("data-selected-page", "");
            const details = selected.closest("details");
            if (details && matchMedia("(width >= 64rem)").matches) details.open = true;
            document.getElementById("dashboard-menu").dispatchEvent(new Event("campus:pagechange"));
        }
        if (focus) {
            document.getElementById("main-content").scrollTop = 0;
            const heading = page.querySelector("[data-page-heading]");
            if (heading) heading.focus({ preventScroll: true });
        }
    }
    document.body.addEventListener("htmx:beforeSwap", function (event) {
        if (event.detail.target?.id !== "dashboard-page") return;
        const xhr = event.detail.xhr;
        if (xhr !== currentRequest) {
            event.detail.shouldSwap = false;
            return;
        }
        if (xhr.status >= 400) {
            event.detail.shouldSwap = false;
            const reason = new DOMParser().parseFromString(xhr.responseText, "text/html")
                .querySelector("main [role=alert]")?.textContent?.trim();
            error(reason || "画面を読み込めませんでした（HTTP " + xhr.status + "）。再度お試しください。", event.detail.elt);
            return;
        }
        const parsed = new DOMParser().parseFromString(xhr.responseText, "text/html");
        if (!parsed.getElementById("dashboard-page")) {
            event.detail.shouldSwap = false;
            const destination = new URL(xhr.responseURL || location.href, location.href);
            if (destination.origin === location.origin && destination.pathname.endsWith("/app/auth/login")) {
                location.assign(destination.href);
            } else {
                error("本文が見つかりません。ページを再読み込みしてください。", event.detail.elt);
            }
        }
    });
    document.body.addEventListener("htmx:afterSwap", function (event) {
        if (event.target.id === "student-schedule") {
            const page = document.getElementById("dashboard-page");
            const changedTab = page.dataset.activeTab !== event.target.dataset.tab;
            page.dataset.activeTab = event.target.dataset.tab;
            clearError();
            sync(changedTab);
            return;
        }
        if (!isMenu(event) && !(event.target instanceof Element && event.target.id === "dashboard-page")) return;
        clearError();
        sync(true);
    });
    ["htmx:sendError", "htmx:timeout"].forEach(function (name) {
        document.body.addEventListener(name, function (event) {
            if (event.detail.xhr === currentRequest) {
                busy(false);
                error("通信できませんでした。接続を確認して再度お試しください。", event.detail.elt);
            }
        });
    });
    // 履歴復元中に認証切れ等でログインHTMLが返った場合、本文へ埋め込まず全体移動。
    document.body.addEventListener("htmx:historyCacheMissLoad", function (event) {
        const xhr = event.detail.xhr;
        const parsed = new DOMParser().parseFromString(xhr.responseText, "text/html");
        if (!parsed.getElementById("dashboard-page")) {
            event.preventDefault();
            location.reload();
        }
    });
    document.body.addEventListener("htmx:historyRestore", function () {
        clearError(); resetRequests(); sync(false);
    });
    window.addEventListener("pagehide", resetRequests);
    window.addEventListener("pageshow", function () { busy(false); sync(false); });
    sync(false);
})();
