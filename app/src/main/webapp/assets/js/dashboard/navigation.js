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
    // タブだけの部分更新や言語変更にも、表示中のラベルを使う。個人名は複製しない。
    function updateTrail() {
        const page = document.getElementById("dashboard-page");
        const section = page?.querySelector("[data-trail-section]");
        const leaf = page?.querySelector("[data-trail-leaf]");
        const tab = page?.querySelector("[data-trail-tab]");
        if (!section || !leaf || !tab) return;
        const primary = page.querySelector("nav.tabs .tab-active");
        // 担当範囲のような絞り込みは、パンくずの階層には含めない。
        const nested = page.querySelector(".settings-tabs ~ nav.tabs .tab-active, .settings-tabs ~ * nav.tabs .tab-active, .student-info-page #student-tabs nav.tabs .tab-active");
        const parent = primary?.textContent.trim();
        const label = nested?.textContent.trim() || parent || page.dataset.pageTitle;
        tab.hidden = !parent || parent === label || parent === section.textContent.trim();
        tab.textContent = tab.hidden ? "" : parent;
        leaf.hidden = page.dataset.activeMenu === "home" || !label || label === section.textContent.trim();
        if (leaf.hidden) {
            section.setAttribute("aria-current", "page");
            leaf.removeAttribute("aria-current");
        } else {
            section.removeAttribute("aria-current");
            leaf.setAttribute("aria-current", "page");
            leaf.textContent = label;
        }
    }
    window.addEventListener("campus:languagechange", updateTrail);
    document.body.addEventListener("htmx:afterSettle", updateTrail);
    function sync(focus) {
        const page = document.getElementById("dashboard-page");
        if (!page) return;
        document.title = window.dashboardI18n?.translate(page.dataset.pageTitle) ?? page.dataset.pageTitle;
        const links = Array.from(document.querySelectorAll("#dashboard-menu a[data-menu-key]"));
        for (const link of links) {
            const selected = link.dataset.menuKey === page.dataset.activeMenu;
            link.toggleAttribute("data-selected-page", selected);
            if (selected) link.setAttribute("aria-current", "page");
            else link.removeAttribute("aria-current");
        }
        updateTrail();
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
