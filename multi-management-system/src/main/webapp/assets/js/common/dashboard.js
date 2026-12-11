(function () {
    "use strict";

    const shell = document.getElementById("dashboard-shell");
    const button = document.getElementById("dashboard-menu-toggle");
    const currentDate = document.getElementById("dashboard-current-date");
    const currentTime = document.getElementById("dashboard-current-time");

    if (currentDate !== null && currentTime !== null) {
        let formatterLocale = null;
        let dateFormatter = null;
        let timeFormatter = null;

        function updateClock() {
            const now = new Date();
            const pad = function (value) {
                return String(value).padStart(2, "0");
            };
            const locale = document.documentElement.lang === "en" ? "en-US" : "ja-JP";

            if (locale !== formatterLocale) {
                dateFormatter = new Intl.DateTimeFormat(locale, {
                    year: "numeric",
                    month: "2-digit",
                    day: "2-digit",
                    weekday: "short"
                });
                timeFormatter = new Intl.DateTimeFormat(locale, {
                    hour: "2-digit",
                    minute: "2-digit",
                    hourCycle: "h23"
                });
                formatterLocale = locale;
            }

            currentDate.dateTime = [
                now.getFullYear(),
                pad(now.getMonth() + 1),
                pad(now.getDate())
            ].join("-");
            currentDate.textContent = dateFormatter.format(now);

            currentTime.dateTime = pad(now.getHours()) + ":" + pad(now.getMinutes());
            currentTime.textContent = timeFormatter.format(now);
        }

        updateClock();
        window.setInterval(updateClock, 15000);
        window.addEventListener("campus:languagechange", updateClock);
    }

    if (shell === null || button === null) {
        return;
    }

    // 誤って複数回読み込まれてもイベントを重複登録しません。
    if (button.dataset.initialized === "true") {
        return;
    }

    button.dataset.initialized = "true";

    const storageKey = "campus-sidebar-collapsed";
    let collapsed = window.matchMedia("(max-width: 639px)").matches;

    try {
        const saved = localStorage.getItem(storageKey);

        if (saved === "true") {
            collapsed = true;
        } else if (saved === "false") {
            collapsed = false;
        }
    } catch (error) {
        // 保存領域が使えなくても開閉できます。
    }

    function applyState() {
        shell.classList.toggle("is-collapsed", collapsed);
        button.classList.toggle("is-open", !collapsed);
        button.setAttribute("aria-expanded", String(!collapsed));

        if (collapsed) {
            button.setAttribute("aria-label", "メニューを展開する");
        } else {
            button.setAttribute("aria-label", "メニューを折りたたむ");
        }
    }

    applyState();

    button.addEventListener("click", function () {
        collapsed = !collapsed;
        applyState();

        try {
            localStorage.setItem(storageKey, String(collapsed));
        } catch (error) {
            // 保存できなくても現在の画面には反映します。
        }
    });
})();