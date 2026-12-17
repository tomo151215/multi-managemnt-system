(() => {
    "use strict";
    const storageKey = "campus-language";
    const languages = ["en", "vi", "id", "ko", "ar", "zh"];
    const dictionaries = window.dashboardTranslations;
    const { english, japanese, placeholders, common } = dictionaries;
    const originalText = new WeakMap();
    const originalAttributes = new WeakMap();
    const skip = "script, style, textarea, [contenteditable], [data-no-translate], [translate=no], option:not([value])";
    const attributes = ["placeholder", "title", "aria-label", "alt", "data-page-title"];
    const selector = attributes.map(name => "[" + name + "]").join(", ");
    const days = [..."日月火水木金土"];
    const weekdays = new Map();
    let activeLanguage = "ja";

    function readLanguage() {
        try {
            return localStorage.getItem(storageKey);
        } catch {
            return activeLanguage;
        }
    }

    function lookup(key) {
        if (activeLanguage === "ja") return key;
        if (Object.hasOwn(common, key)) return common[key][languages.indexOf(activeLanguage)];
        const dictionary = activeLanguage === "en" ? english : dictionaries[activeLanguage];
        if (dictionary && Object.hasOwn(dictionary, key)) return dictionary[key];
        return Object.hasOwn(english, key) ? english[key] : key;
    }

    function format(template, ...values) {
        return lookup(template).replace(/\{(\d+)\}/g, (_, index) => values[index]);
    }

    function weekday(key) {
        if (!weekdays.has(activeLanguage)) {
            const formatter = new Intl.DateTimeFormat(activeLanguage, { weekday: "short", timeZone: "UTC" });
            weekdays.set(activeLanguage, days.map((_, i) => formatter.format(Date.UTC(2023, 0, i + 1))));
        }
        return weekdays.get(activeLanguage)[days.indexOf(key)];
    }

    // 「日」「月」は期間の単位にもなるため、単独の曜日は時間割に限定する。
    function timetableLabel(value) {
        if (days.includes(value)) return weekday(value);
        return value
            .replace(/^(\d{4})年(\d{1,2})月(?:(\d{1,2})日)?/, (_, y, m, d) => d ? y + "/" + m + "/" + d : y + "/" + m)
            .replace(/（([月火水木金土日])）/, (_, day) => " (" + weekday(day) + ")")
            .replace(/(^| )(開校|休日|休校|長期休暇|日程未設定)(?= |$)/, (_, space, kind) => space + lookup(kind))
            .replace(/学校予定(\d+)件/, (_, n) => format("学校予定{0}件", n))
            .replace(/就職関連予定\s*(\d+)件/, (_, n) => format("就職関連予定{0}件", n))
            .replace(/^学校(\d+)$/, (_, n) => format("学校{0}", n))
            .replace(/^就活(\d+)$/, (_, n) => format("就活{0}", n))
            .replace(/^(\d+)件$/, "$1")
            .replace(/^(.+)の授業$/, (_, day) => format("{0}の授業", day));
    }

    function slotDescription(slot) {
        return slot.replace(/^([月火水木金])曜 /, (_, day) => weekday(day) + " ")
            .replace(/（(\d{4}-\d{2}-\d{2})版）$/, (_, date) => " " + format("（{0}版）", date))
            .replace(/ ／ 座席表未設定$/, () => " ／ " + lookup("座席表未設定"));
    }

    // サーバーの検証結果には日付・件数・クラス名が含まれる。固定部分だけを翻訳し、
    // 可変部分は原文のままテキストとして差し込む。
    function notice(key) {
        const exit = key.match(/^在籍終了日（(\d{4}-\d{2}-\d{2})）より後に担当が残っています。先に(.+)を済ませてください。$/u);
        if (exit) {
            const adjustments = exit[2].match(/^(?:担任交代（(\d{4})年度 (.+?)）)?(?:と)?(?:時間割の調整（(\d{4}-\d{2}-\d{2})の授業以降）)?$/u);
            if (adjustments) {
                const [, year, group, date] = adjustments;
                const tasks = [];
                if (year) tasks.push(format("担任交代（{0} {1}）", format("{0}年度", year), group));
                if (date) tasks.push(format("時間割の調整（{0}の授業以降）", date));
                if (tasks.length) return format("在籍終了日（{0}）より後に担当が残っています。先に{1}を済ませてください。",
                    exit[1], new Intl.ListFormat(activeLanguage).format(tasks));
            }
        }
        if (/^[月火水木金]曜 /.test(key)) {
            return key.replace(/^(.+) の配置を外します。$/, (_, slot) => format("{0} の配置を外します。", slotDescription(slot)))
                .replace(/^(.+) を追加します。$/, (_, slot) => format("{0} を追加します。", slotDescription(slot)))
                .replace(/^(.+) から ([月火水木金]曜 .+) に変更します。$/,
                    (_, old, next) => format("{0} から {1} に変更します。", slotDescription(old), slotDescription(next)));
        }
        return key
            .replace(/^(卒業日・退学日の当日以降に教職員が手動で停止できます。)?\s*登録日は(\d{4}-\d{2}-\d{2})です。$/,
                (_, info, date) => (info ? lookup(info) + " " : "") + format("登録日は{0}です。", date))
            .replace(/^担当期間（(\d{4}-\d{2}-\d{2})〜(\d{4}-\d{2}-\d{2})）を通して在籍する担任を選択してください。$/,
                (_, start, end) => format("担当期間（{0}〜{1}）を通して在籍する担任を選択してください。", start, end))
            .replace(/^(\d{4})年度の前後期と年間カレンダーを登録しました。土日と日本の祝休日を反映しました。$/,
                (_, year) => format("{0}年度の前後期と年間カレンダーを登録しました。土日と日本の祝休日を反映しました。", year))
            .replace(/^(学科|コース|年度クラス|科目|教室|資格)名は(\d+)文字以内で入力してください。$/,
                (_, field, limit) => format("{0}は{1}文字以内で入力してください。", lookup(field + "名"), limit))
            .replace(/^(学科|コース|年度クラス|科目|教室|資格)を更新しました。$/,
                (_, field) => format("{0}を更新しました。", lookup(field)))
            .replace(/^週時間割を更新しました。授業 (\d+) 件と名簿の延べ (\d+) 人分を作成しました。$/,
                (_, classes, people) => format("週時間割を更新しました。授業 {0} 件と名簿の延べ {1} 人分を作成しました。", classes, people))
            .replace(/^(\d{4}-\d{2}-\d{2}) に確定済みまたは出欠記録のある授業があります。対象期間を変更してください。$/,
                (_, date) => format("{0} に確定済みまたは出欠記録のある授業があります。対象期間を変更してください。", date))
            .replace(/^(\d{4}-\d{2}-\d{2}) の日別変更でこの配置または空欄時限を使用しています。先に日別変更を確認してください。$/,
                (_, date) => format("{0} の日別変更でこの配置または空欄時限を使用しています。先に日別変更を確認してください。", date))
            .replace(/^DBの削除は完了しました。隔離中の写真(\d+)件を削除できませんでした。写真保存先の復旧手順を確認してください。$/,
                (_, n) => format("DBの削除は完了しました。隔離中の写真{0}件を削除できませんでした。写真保存先の復旧手順を確認してください。", n));
    }

    function translate(value, element) {
        const text = value.trim();
        if (!text) return value;
        const key = Object.hasOwn(japanese, text) ? japanese[text] : text;
        let translated = activeLanguage !== "ja" && /^[0-9]+年$/.test(key)
            ? format("{0}年", key.slice(0, -1)) : lookup(key);
        if (activeLanguage !== "ja" && translated === key) {
            if (key.endsWith("の子メニュー")) {
                translated = format("{0}の子メニュー", lookup(key.slice(0, -"の子メニュー".length)));
            } else if (key.startsWith("画面を読み込めませんでした（HTTP ")) {
                translated = key.replace(/^画面を読み込めませんでした（HTTP (\d+)）。再度お試しください。$/,
                    (_, status) => format("HTTPエラー {0}", status));
            } else if (key.startsWith("PDF出力には")) {
                translated = key.replace(/^PDF出力には(.+)を入力して保存してください。$/,
                    (_, fields) => format("PDF出力には{0}を入力して保存してください。", fields.split("・").map(lookup).join(", ")));
            } else if (key.endsWith("。")) {
                translated = notice(key);
            } else if (days.includes(key) && element?.closest(".settings-page .table-pin-cols th[scope=row]")) {
                translated = weekday(key);
            } else {
                translated = key.replace(/\[([^\]]+)\]/g, (match, label) => {
                    if (!Object.hasOwn(placeholders, label)) return match;
                    return "[" + (activeLanguage === "en" ? placeholders[label] : lookup(label)) + "]";
                }).replace(/^(\d{4})年度$/, (_, y) => format("{0}年度", y))
                    .replace(/^(\d+)行(\d+)列$/, (_, row, col) => format("{0}行{1}列", row, col))
                    .replace(/^(\d+)\s*人$/, (_, n) => n === "1" && activeLanguage === "en" ? "1 student" : format("{0}人", n))
                    .replace(/^(\d+)\s*件$/, (_, n) => {
                        if (element?.closest(".schedule-page")) return n;
                        if (activeLanguage === "en" && n === "1") return "1 record";
                        return n + (["ko", "zh"].includes(activeLanguage) ? "" : " ") + lookup("件").trim();
                    })
                    .replace(/^(卒業日|退学日)\s+(\d{4}-\d{2}-\d{2})$/, (_, field, date) => lookup(field) + " " + date)
                    .replace(/^(\d{4}-\d{2}-\d{2}\s*〜\s*)(未設定|授業週|非授業週)$/, (_, date, type) => date + lookup(type))
                    .replace(/^(\d+)限$/, (_, n) => format("{0}限", n))
                    .replace(/^(\d+(?:\.\d+)?)点$/, (_, n) => format("{0}点", n));
                if (/[年月火水木金土日件学活授（]/.test(translated) && element?.closest(".schedule-page")) {
                    translated = timetableLabel(translated);
                }
            }
        }
        return value.replace(text, () => translated);
    }

    // 画面側で書き換えられた値は新しい原文として保持し、言語変更を重ねても訳文を再翻訳しない。
    function localized(records, target, current, element, shortLabel) {
        const prior = records.get(target);
        const source = prior?.translated === current ? prior.source : current;
        const translated = shortLabel || translate(source, element);
        records.set(target, { source, translated });
        return translated;
    }

    function translateAttributes(element) {
        if (element.closest(skip)) return;
        if (!originalAttributes.has(element)) originalAttributes.set(element, new Map());
        const records = originalAttributes.get(element);
        for (const name of attributes) {
            if (!element.hasAttribute(name)) continue;
            const value = element.getAttribute(name);
            const next = localized(records, name, value, element);
            if (next !== value) element.setAttribute(name, next);
        }
    }

    // スマートフォンのドックは6列のため、表示だけ短縮する。
    const dockLabels = { home: "ホーム短縮", timetable: "時間割短縮", career: "就職短縮",
        attendance: "出欠短縮", grades: "成績短縮", qualifications: "資格短縮" };
    function applyTo(root = document.documentElement) {
        if (!root) return;
        const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
            acceptNode(node) {
                return node.parentElement && node.nodeValue.trim() && !node.parentElement.closest(skip)
                    ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
            }
        });
        let node;
        while ((node = walker.nextNode())) {
            const element = node.parentElement;
            const dock = activeLanguage !== "ja" && element.classList.contains("dock-label")
                && dockLabels[element.closest("a")?.dataset.menuKey];
            const next = localized(originalText, node, node.nodeValue, element, dock && lookup(dock));
            if (node.nodeValue !== next) node.nodeValue = next;
        }
        if (root.matches?.(selector)) translateAttributes(root);
        root.querySelectorAll(selector).forEach(translateAttributes);
        const page = document.getElementById("dashboard-page");
        if (page?.dataset.pageTitle && document.title !== page.dataset.pageTitle) document.title = page.dataset.pageTitle;
    }

    function applyLanguage(language) {
        const previous = activeLanguage;
        activeLanguage = languages.includes(language) ? language : "ja";
        document.documentElement.lang = activeLanguage;
        document.documentElement.dir = activeLanguage === "ar" ? "rtl" : "ltr";
        applyTo();
        document.querySelectorAll("[data-language-choice]").forEach(button => {
            button.setAttribute("aria-pressed", String(button.dataset.languageChoice === activeLanguage));
        });
        if (previous !== activeLanguage) window.dispatchEvent(new CustomEvent("campus:languagechange", {
            detail: { language: activeLanguage }
        }));
    }

    const open = document.getElementById("language-open");
    const dialog = document.getElementById("language-dialog");
    open?.addEventListener("click", () => {
        dialog.showModal();
        dialog.querySelector('[aria-pressed="true"]')?.focus({ preventScroll: true });
    });
    dialog?.addEventListener("close", () => open?.focus({ preventScroll: true }));
    document.querySelectorAll("[data-language-choice]").forEach(button => {
        button.addEventListener("click", () => {
            applyLanguage(button.dataset.languageChoice);
            try {
                localStorage.setItem(storageKey, activeLanguage);
            } catch {
                // Storage may be blocked. The current page still supports switching.
            }
            dialog.close();
        });
    });
    document.body.addEventListener("htmx:afterSwap", event => applyTo(event.target));
    document.body.addEventListener("htmx:historyRestore", () => applyTo(document.getElementById("main-content")));
    window.addEventListener("pageshow", event => {
        if (event.persisted) applyLanguage(readLanguage());
    });

    window.dashboardI18n = {
        getLanguage: () => activeLanguage,
        applyTo,
        translate: value => translate(value),
        format,
        sourceText: element => Array.from(element.childNodes)
            .map(node => originalText.get(node)?.source ?? node.textContent).join("").trim(),
        source: (element, attribute) => originalAttributes.get(element)?.get(attribute)?.source
            ?? element.getAttribute(attribute)
    };
    applyLanguage(readLanguage());
})();
