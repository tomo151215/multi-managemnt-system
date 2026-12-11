(function () {
    "use strict";

    const storageKey = "campus-language";
    const english = {
        "メニューを折りたたむ": "Collapse menu",
        "メニューを展開する": "Expand menu",
        "メインメニュー": "Main menu",
        "アプリロゴ": "Application logo",
        "現在の日付と時刻": "Current date and time",
        "Gmailでメールを作成（別ウィンドウ）": "Compose email in Gmail (opens in a new window)",
        "Gmailでメールを作成": "Compose email in Gmail",
        "アカウントメニューを開く": "Open account menu",
        "アカウントメニュー": "Account menu",
        "プロフィール画像": "Profile picture",
        "テーマを変更": "Change theme",
        "テーマ": "Theme",
        "ライト": "Light",
        "ダーク": "Dark",
        "ログアウト": "Log out",
        "準備中": "Coming soon",
        "生徒ホーム": "Student Home",
        "教職員ホーム": "Staff Home",
        "生徒情報": "Student Profile",
        "生徒要録": "Student Records",
        "出席情報": "Attendance",
        "時間割": "Timetable",
        "成績・評価": "Grades & Evaluation",
        "就職活動": "Career Services",
        "設定": "Settings",
        "生徒ホームの表示領域": "Student Home",
        "本人向けのお知らせと概要を表示します。": "View personal announcements and an overview.",
        "教職員ホームの表示領域": "Staff Home",
        "教職員向けの業務概要を表示します。": "View an overview of staff tasks.",
        "出席情報の表示領域": "Attendance",
        "クラスや日付を選び、出欠状況を確認・登録します。": "Select a class and date to review or record attendance.",
        "時間割の表示領域": "Timetable",
        "年度・学期・クラスなどで時間割を確認します。": "View timetables by academic year, term, and class.",
        "成績・評価の表示領域": "Grades & Evaluation",
        "学期別評価点と年間成績を管理します。": "Manage term grades and annual results.",
        "就職活動の表示領域": "Career Services",
        "生徒の応募状況と選考の進捗を確認します。": "Review students' applications and selection progress.",
        "本人の応募企業と選考予定・結果を管理します。": "Manage your applications, interview schedule, and results.",
        "設定の表示領域": "Settings",
        "要件で確定した設定項目を管理します。": "Manage the settings defined by the requirements.",
        "この本文はダミーです。データの取得・保存はまだ行いません。": "This is placeholder content. Data is not loaded or saved yet.",
        "検索・表示条件": "Search & Filters",
        "学年": "Grade",
        "すべて": "All",
        "1年": "Grade 1",
        "2年": "Grade 2",
        "学科": "Department",
        "ITビジネス科": "IT Business",
        "Webクリエイター科": "Web Creator",
        "CGデザイン科": "CG Design",
        "コース": "Course",
        "プログラマコース": "Programming",
        "ゲームプログラマコース": "Game Programming",
        "動画・グラフィックデザインコース": "Video & Graphic Design",
        "アプリエンジニアコース": "Application Engineering",
        "3DCG・VFXコース": "3D CG & VFX",
        "アニメ・イラストコース": "Animation & Illustration",
        "生徒名": "Student Name",
        "生徒名を入力": "Enter a student name",
        "検索": "Search",
        "生徒一覧": "Student List",
        "並び替え要素": "Sort By",
        "並び替え順": "Sort Order",
        "学籍番号": "Student ID",
        "氏名": "Name",
        "出席率": "Attendance Rate",
        "科目": "Subject",
        "出力": "Export",
        "昇順": "Ascending",
        "降順": "Descending",
        "学籍番号：[学籍番号]": "Student ID: [Student ID]",
        "在籍状態：[学期在籍状態]": "Enrollment Status: [Term Enrollment Status]",
        "[姓][名] （[姓ふりがな][名ふりがな]）": "[Last Name][First Name] ([Last Name Reading][First Name Reading])",
        "[学科名][コース名] / [学年][クラス名] （担任：[姓] [名] 先生）": "[Department][Course] / [Grade][Class] (Homeroom Teacher: [Last Name] [First Name])",
        "[学科名][コース名][学年]": "[Department][Course][Grade]",
        "[電話番号][連絡用メールアドレス][郵便番号][住所]": "[Phone Number][Contact Email][Postal Code][Address]",
        "表示年度：": "Academic Year:",
        "学校メールアドレス": "School Email",
        "生年月日 / 性別": "Date of Birth / Gender",
        "登録連絡先（電話番号）": "Registered Phone Number",
        "登録現住所": "Registered Address",
        "認定出席ペース": "Credited Attendance Pace",
        "（通常授業）": "(Regular Classes)",
        "資格取得状況（確定合格）": "Qualifications (Passed)",
        "0 件合格": "0 passed",
        "履修科目・公開評価平均": "Enrolled Subjects & Published Grade Average",
        "10科目 / 100.0点": "10 subjects / 100.0 points",
        "公開済 ○科目（HR・未公開科目除く）": "○ published subjects (excluding homeroom and unpublished subjects)",
        "①出欠履歴": "① Attendance History",
        "②科目別コマ数": "② Attendance by Subject",
        "③履修科目・成績": "③ Enrolled Subjects & Grades",
        "④資格取得一覧": "④ Qualifications",
        "出欠履歴": "Attendance History",
        "学期": "Term",
        "出欠区分": "Attendance Status",
        "出席": "Present",
        "公欠": "Authorized Absence",
        "遅刻": "Late",
        "欠席": "Absent",
        "早退": "Left Early",
        "認定1コマ": "1 credited period",
        "認定0コマ": "0 credited periods",
        "授業コマ出欠履歴（日別）": "Daily Class Attendance",
        "日付": "Date",
        "時限": "Period",
        "科目名（行事含む）": "Subject (including events)",
        "区分": "Type",
        "確定出欠": "Final Attendance Status",
        "認定コマ": "Credited Periods",
        "科目別 出席コマ実績": "Attendance by Subject",
        "実施済コマ": "Periods Held",
        "現在ペース": "Current Pace",
        "必要認定": "Required Credits",
        "残り認定": "Credits Remaining",
        "実施済み総コマ": "Total Periods Held",
        "0 コマ": "0 periods",
        "認定出席コマ": "Credited Attendance",
        "0 コマ（出席率 0%）": "0 periods (0% attendance)",
        "見込み必要認定コマ": "Projected Credits Needed",
        "0 コマ（残り必要 0 コマ）": "0 periods (0 remaining)",
        "残り欠席可能コマ目安": "Estimated Absences Remaining",
        "履修科目・公開評価点": "Enrolled Subjects & Published Grades",
        "表示区分：": "Visibility:",
        "公開中": "Published",
        "未公開": "Unpublished",
        "本人評価点": "Student Grade",
        "集団平均": "Group Average",
        "偏差値": "Standard Score",
        "状態": "Status",
        "資格取得実績一覧": "Qualifications Earned",
        "受験日": "Exam Date",
        "資格名称": "Qualification",
        "結果": "Result",
        "取得日": "Date Earned",
        "有効期限・状態": "Expiration / Status",
        "就活進捗": "Career Progress",
        "企業名": "Company",
        "選考種別名": "Selection Type",
        "実施状況": "Status",
        "選考結果区分": "Selection Result",
        "進捗区分": "Progress",
        "資格取得・受験記録": "Qualifications & Exam Records",
        "受験日：[受験日]": "Exam Date: [Exam Date]",
        "[有効期限日]（[有効期限区分]）": "[Expiration Date] ([Expiration Status])",
        "[評価点] 点": "[Grade] points",
        "合否区分（結果待ち）": "Result (Pending)",
        "資格名": "Qualification",
        "主催団体名": "Organization",
        "受験日／資格取得日": "Exam / Date Earned",
        "有効期限日": "Expiration Date",
        "合否区分": "Result",
        "出欠・進級目安": "Attendance & Promotion Outlook",
        "認定／実施（A/T）": "Credited / Held (A/T)",
        "現在率": "Current Rate",
        "残り必要／残り予測（R/F）": "Remaining Required / Forecast (R/F)",
        "見込み判定": "Projected Outcome",
        "成績": "Grades",
        "科目名": "Subject",
        "学期順(1)": "Term 1",
        "学期順(2)": "Term 2",
        "年間平均": "Annual Average",
        "評価区分": "Grade",
        "合計": "Total",
        "資格": "Qualifications",
        "出席PDF・成績PDF帳票出力": "Export Attendance & Grade Reports",
        "閉じる": "Close",
        "任意の学校連絡事項": "Optional School Message",
        "帳票PDFを出力": "Export PDF Report",
        "PDFプレビュー": "PDF Preview",
        "A4 帳票イメージ": "A4 Report Preview",
        "プレビュー表示は準備中です。": "Preview is coming soon.",
        "本文が見つかりません。ページを再読み込みしてください。": "Page content was not found. Reload the page.",
        "通信できませんでした。接続を確認して再度お試しください。": "Unable to connect. Check your connection and try again."
    };

    const japanese = {
        "Home": "ホーム",
        "Profile": "プロフィール",
        "Career": "就職活動",
        "Attendance": "出欠",
        "Timetable": "時間割",
        "Students": "生徒",
        "Grades": "成績",
        "Settings": "設定",
        "Toggle Career submenu": "就職活動メニューを開閉",
        "Toggle Attendance submenu": "出欠メニューを開閉",
        "Toggle Timetable submenu": "時間割メニューを開閉",
        "Toggle Grades submenu": "成績メニューを開閉",
        "Toggle Settings submenu": "設定メニューを開閉",
        "Progress & Statistics": "進捗・統計",
        "Venue Reservations": "会場予約",
        "Resume & Certificates": "履歴書・証明書",
        "Classes": "授業",
        "Advance Notice Management": "事前連絡管理",
        "Attendance History & Corrections": "出欠履歴・修正",
        "Weekly Timetable": "週間時間割",
        "Annual Calendar": "年間カレンダー",
        "View Grades": "成績確認",
        "Grade Corrections": "成績修正",
        "School & Academic Year": "学校・学年度",
        "Curriculum & Evaluation": "教育課程・評価",
        "Timetable & Attendance": "時間割・出欠",
        "Classrooms & Seating": "教室・座席",
        "Account": "アカウント",
        "Certificates & Qualifications": "証明書・資格",
        "Log out": "ログアウト",
        "User Name": "ユーザー名",
        "Student Home": "生徒ホーム",
        "Staff Home": "教職員ホーム",
        "Student Profile": "生徒情報",
        "Student Records": "生徒要録",
        "Grades & Evaluation": "成績・評価",
        "Career Services": "就職活動",
        "Coming soon": "準備中"
    };

    const placeholders = {
        "姓": "Last Name",
        "名": "First Name",
        "姓ふりがな": "Last Name Reading",
        "名ふりがな": "First Name Reading",
        "学籍番号": "Student ID",
        "学期": "Term",
        "区分": "Type",
        "実施済コマ": "Periods Held",
        "表示年度": "Academic Year",
        "表示区分": "Visibility",
        "学期在籍状態": "Term Enrollment Status",
        "学科名": "Department",
        "コース名": "Course",
        "学年": "Grade",
        "クラス名": "Class",
        "電話番号": "Phone Number",
        "連絡用メールアドレス": "Contact Email",
        "郵便番号": "Postal Code",
        "住所": "Address",
        "学校配布メールアドレス": "School Email",
        "生年月日": "Date of Birth",
        "性別": "Gender",
        "学期名": "Term Name",
        "資格取得日": "Date Earned",
        "出欠区分": "Attendance Status",
        "件数": "Count",
        "科目名": "Subject",
        "実施済みコマ": "Periods Held",
        "認定コマ": "Credited Periods",
        "表示年度": "Academic Year",
        "表示区分": "Visibility",
        "在籍ステータス": "Enrollment Status",
        "年度名": "Academic Year",
        "資格名": "Qualification",
        "主催団体名": "Organization",
        "受験日": "Exam Date",
        "有効期限日": "Expiration Date",
        "合否区分": "Result",
        "企業名": "Company",
        "選考種別名": "Selection Type",
        "実施状況": "Status",
        "選考結果区分": "Selection Result",
        "進捗区分": "Progress",
        "学期順(1)": "Term 1",
        "学期順(2)": "Term 2",
        "年間平均": "Annual Average",
        "評価区分": "Grade",
        "科目区分": "Subject Type",
        "評価点": "Grade",
        "確定出欠": "Final Attendance Status",
        "実施済コマ": "Periods Held",
        "必要認定": "Required Credits",
        "残り認定": "Credits Remaining",
        "有効期限区分": "Expiration Status",
        "科目名（行事含む）": "Subject (including events)"
    };

    let activeLanguage = "ja";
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

    function updateMenuButton() {
        const button = document.getElementById("dashboard-menu-toggle");
        const shell = document.getElementById("dashboard-shell");
        if (!button || !shell) return;

        const collapsed = shell.classList.contains("is-collapsed");
        const labels = activeLanguage === "en"
            ? ["Collapse menu", "Expand menu"]
            : ["メニューを折りたたむ", "メニューを展開する"];
        button.setAttribute("aria-label", labels[collapsed ? 1 : 0]);
    }

    function applyLanguage(language) {
        activeLanguage = language === "en" ? "en" : "ja";
        document.documentElement.lang = activeLanguage;

        const walker = document.createTreeWalker(
            document.documentElement,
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
            node.nodeValue = translateValue(originalText.get(node), activeLanguage);
        }

        document.querySelectorAll("[placeholder], [title], [aria-label], [alt], [data-page-title]").forEach(function (element) {
            ["placeholder", "title", "aria-label", "alt", "data-page-title"].forEach(function (name) {
                if (!element.hasAttribute(name)) return;
                const original = originalAttribute(element, name);
                element.setAttribute(name, translateValue(original, activeLanguage));
            });
        });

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

        updateMenuButton();
        window.dispatchEvent(new CustomEvent("campus:languagechange", {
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

    const menuButton = document.getElementById("dashboard-menu-toggle");
    if (menuButton) {
        menuButton.addEventListener("click", updateMenuButton);
    }

    document.body.addEventListener("htmx:afterSwap", function () {
        applyLanguage(activeLanguage);
    });
    document.body.addEventListener("htmx:historyRestore", function () {
        applyLanguage(activeLanguage);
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
