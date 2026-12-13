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

    function translateValue(value, language) {
        const dictionary = language === "en" ? english : japanese;
        const trimmed = value.trim();
        let translated = dictionary[trimmed];

        if (translated === undefined && language === "en") {
            const httpError = trimmed.match(/^画面を読み込めませんでした（HTTP (\d+)）。再度お試しください。$/);
            if (httpError) {
                translated = "Unable to load the page (HTTP " + httpError[1] + "). Please try again.";
            }
        }

        if (translated === undefined && language === "en") {
            translated = trimmed.replace(/\[([^\]]+)\]/g, function (match, label) {
                return placeholders[label] ? "[" + placeholders[label] + "]" : match;
            });
            translated = translated.replace(/^(\d{4})年度$/, "Academic Year $1");
            translated = translated.replace(/^(\d+)限$/, "Period $1");
            translated = translated.replace(/^(\d+(?:\.\d+)?)点$/, "$1 points");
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
                : translateValue(originalText.get(node), activeLanguage);
            if (node.nodeValue !== next) node.nodeValue = next;
        }

        root.querySelectorAll("[placeholder], [title], [aria-label], [alt], [data-page-title]").forEach(function (element) {
            if (element.closest("[data-no-translate]")) return;
            ["placeholder", "title", "aria-label", "alt", "data-page-title"].forEach(function (name) {
                if (!element.hasAttribute(name)) return;
                const original = originalAttribute(element, name);
                element.setAttribute(name, translateValue(original, activeLanguage));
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
            if (dropdown) dropdown.open = false;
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
        translate: function (value) {
            return translateValue(value, activeLanguage);
        }
    };

    applyLanguage(readLanguage());
})();
