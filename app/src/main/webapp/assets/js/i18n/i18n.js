(function () {
    "use strict";

    const storageKey = "campus-language";
    const { english, japanese, placeholders } = window.dashboardTranslations;
    let activeLanguage = "ja";
    const dockLabels = { home: "Home", timetable: "Classes", career: "Jobs", attendance: "Roll", grades: "Grades", qualifications: "Certs" };
    const originalText = new WeakMap();
    const originalAttributes = new WeakMap();

    function readLanguage() {
        try {
            return localStorage.getItem(storageKey) === "en" ? "en" : "ja";
        } catch (error) {
            return "ja";
        }
    }

    // 「日」「月」は他の画面では期間の単位にもなるため、曜日の変換は時間割に限定する。
    const weekdays = { 月: "Mon", 火: "Tue", 水: "Wed", 木: "Thu", 金: "Fri", 土: "Sat", 日: "Sun" };
    function timetableLabel(value) {
        if (Object.hasOwn(weekdays, value)) return weekdays[value];
        return value
            .replace(/^(\d{4})年(\d{1,2})月(?:(\d{1,2})日)?/, (_, y, m, d) => d ? y + "/" + m + "/" + d : y + "/" + m)
            .replace(/（([月火水木金土日])）/, (_, day) => " (" + weekdays[day] + ")")
            .replace(/(^| )(開校|休日|休校|長期休暇|日程未設定)(?= |$)/, (_, space, kind) => space + english[kind])
            .replace(/学校予定(\d+)件/, "School events: $1")
            .replace(/就職関連予定\s*(\d+)件/, "Career events: $1")
            .replace(/^学校(\d+)$/, "Sch $1")
            .replace(/^就活(\d+)$/, "Job $1")
            .replace(/^(\d+)件$/, "$1")
            .replace(/の授業$/, " classes");
    }

    function translateValue(value, language, element) {
        const dictionary = language === "en" ? english : japanese;
        const trimmed = value.trim();
        let translated = Object.hasOwn(dictionary, trimmed) ? dictionary[trimmed] : undefined;

        if (language === "en" && trimmed.endsWith("の子メニュー")) {
            const section = trimmed.slice(0, -"の子メニュー".length);
            translated = (english[section] ?? section) + " submenu";
        }

        if (translated === undefined && language === "en") {
            const httpError = trimmed.match(/^画面を読み込めませんでした（HTTP (\d+)）。再度お試しください。$/);
            if (httpError) {
                translated = "Unable to load the page (HTTP " + httpError[1] + "). Please try again.";
            }
            const missingFields = trimmed.match(/^PDF出力には(.+)を入力して保存してください。$/);
            if (missingFields) {
                const labels = missingFields[1].split("・").map(field => english[field] ?? field);
                translated = "Complete and save the following fields before exporting the PDF. " + labels.join(", ");
            }
        }

        if (translated === undefined && language === "en") {
            translated = trimmed.replace(/\[([^\]]+)\]/g, function (match, label) {
                return placeholders[label] ? "[" + placeholders[label] + "]" : match;
            });
            translated = translated.replace(/^(\d{4})年度$/, "Academic Year $1");
            translated = translated.replace(/^(\d+)限$/, "Period $1");
            translated = translated.replace(/^(\d+(?:\.\d+)?)点$/, "$1 points");
            if (/[年月火水木金土日件学活授（]/.test(translated) && element?.closest(".schedule-page")) {
                translated = timetableLabel(translated);
            }
        }

        if (translated === undefined) {
            return value;
        }

        const leading = value.match(/^\s*/)[0];
        const trailing = value.match(/\s*$/)[0];
        return leading + translated + trailing;
    }

    function originalAttribute(element, name) {
        let values = originalAttributes.get(element);
        if (!values) {
            values = new Map();
            originalAttributes.set(element, values);
        }
        if (!values.has(name)) {
            values.set(name, element.getAttribute(name));
        }
        return values.get(name);
    }

    function applyLanguage(language, root = document.documentElement) {
        const previous = document.documentElement.lang;
        activeLanguage = language === "en" ? "en" : "ja";
        if (previous !== activeLanguage) document.documentElement.lang = activeLanguage;

        const walker = document.createTreeWalker(
            root,
            NodeFilter.SHOW_TEXT,
            {
                acceptNode: function (node) {
                    const parent = node.parentElement;
                    if (!parent || parent.closest("script, style, .language-switcher, [data-no-translate]")) {
                        return NodeFilter.FILTER_REJECT;
                    }
                    return NodeFilter.FILTER_ACCEPT;
                }
            }
        );

        let node;
        while ((node = walker.nextNode())) {
            if (!originalText.has(node)) {
                originalText.set(node, node.nodeValue);
            }
            const dock = activeLanguage === "en" && node.parentElement.classList.contains("dock-label");
            const next = dock ? dockLabels[node.parentElement.closest("a").dataset.menuKey]
                : translateValue(originalText.get(node), activeLanguage, node.parentElement);
            if (node.nodeValue !== next) node.nodeValue = next;
        }

        root.querySelectorAll("[placeholder], [title], [aria-label], [alt], [data-page-title]").forEach(function (element) {
            if (element.closest("[data-no-translate]")) return;
            ["placeholder", "title", "aria-label", "alt", "data-page-title"].forEach(function (name) {
                if (!element.hasAttribute(name)) return;
                const original = originalAttribute(element, name);
                element.setAttribute(name, translateValue(original, activeLanguage, element));
            });
        });

        if (root !== document.documentElement) {
            const page = document.getElementById("dashboard-page");
            if (page?.dataset.pageTitle) document.title = translateValue(page.dataset.pageTitle, activeLanguage);
            return;
        }
        const selector = document.querySelector(".language-switcher > summary");
        if (selector) {
            const label = activeLanguage === "en" ? "Select language" : "言語を選択";
            selector.setAttribute("aria-label", label);
            selector.setAttribute("title", label);
        }

        document.querySelectorAll("[data-language-choice]").forEach(function (button) {
            button.setAttribute(
                "aria-pressed",
                String(button.dataset.languageChoice === activeLanguage)
            );
        });

        const page = document.getElementById("dashboard-page");
        if (page && page.dataset.pageTitle) {
            document.title = page.dataset.pageTitle;
        }

        if (previous !== activeLanguage) window.dispatchEvent(new CustomEvent("campus:languagechange", {
            detail: { language: activeLanguage }
        }));
    }

    function setLanguage(language) {
        activeLanguage = language === "en" ? "en" : "ja";
        try {
            localStorage.setItem(storageKey, activeLanguage);
        } catch (error) {
            // Language switching still works for the current page.
        }
        applyLanguage(activeLanguage);
    }

    document.querySelectorAll("[data-language-choice]").forEach(function (button) {
        button.addEventListener("click", function () {
            setLanguage(button.dataset.languageChoice);
            const dropdown = button.closest(".language-switcher");
            if (dropdown) {
                dropdown.open = false;
                dropdown.querySelector("summary").focus({ preventScroll: true });
            }
        });
    });

    document.body.addEventListener("htmx:afterSwap", function (event) {
        applyLanguage(activeLanguage, event.target);
    });
    document.body.addEventListener("htmx:historyRestore", function () {
        applyLanguage(activeLanguage, document.getElementById("main-content"));
    });
    window.addEventListener("pageshow", function () {
        applyLanguage(readLanguage());
    });

    window.dashboardI18n = {
        getLanguage: function () {
            return activeLanguage;
        },
        applyTo: function (root) {
            applyLanguage(activeLanguage, root);
        },
        translate: function (value) {
            return translateValue(value, activeLanguage);
        }
    };

    applyLanguage(readLanguage());
})();
