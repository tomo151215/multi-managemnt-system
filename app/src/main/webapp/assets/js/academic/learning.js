(() => {
    "use strict";
    const ready = new WeakSet();
    const translate = label => window.dashboardI18n?.translate(label) ?? label;
    const iso = date => date.toISOString().slice(0,10);
    const plus = (date,days) => new Date(+date + days * 86400000);
    const make = (tag,text,css) => {
        const node = document.createElement(tag);
        if (text != null) node.textContent = text;
        if (css) node.className = css;
        return node;
    };

    function heatmap(root) {
        const year = Number(root.dataset.year);
        const begin = new Date(Date.UTC(year,3,1));
        const end = new Date(Date.UTC(year+1,2,31));
        // Preserve the complete source for HTMX history restores, even after switching periods.
        const data = [...root.querySelector("template").content.cloneNode(true).querySelectorAll("button")];
        const body = root.querySelector(".heat-body");
        const info = root.querySelector(".heat-info");
        const content = root.closest(".dashboard-content");
        // Keep row and column labels in sync even where the timetable has gaps.
        const axes = new Map();
        let current;
        const clearSelection = () => {
            if (!current) return;
            for (const label of axes.get(current)) label.classList.remove("heat-axis-active");
            current.setAttribute("aria-pressed","false");
            current = null;
            if (info.hidePopover && info.matches(":popover-open")) info.hidePopover();
            info.hidden = true;
        };
        const choices = [...root.querySelectorAll("[data-scale]")];
        const kinds = new Map([...root.querySelectorAll(".heat-legend button")].map(button => [button.dataset.kind, button]));
        const result = root.querySelector(".heat-result");
        const dates = new Map();
        const periods = new Map();
        let scale = body.dataset.zoom || "month";
        let filter = root.querySelector('.heat-legend [aria-pressed="true"]')?.dataset.kind;
        let anchor = new Date(root.dataset.anchor);
        if (anchor < begin || anchor > end) anchor = new Date(data.at(-1)?.dataset.date || begin);
        for (const cell of data) {
            const {date,period,start} = cell.dataset;
            if (!dates.has(date)) dates.set(date, new Map());
            // 同じ表示名の時限がある日も、別々のマスを保つ。
            let index = 1;
            let key = period;
            while (dates.get(date).has(key)) key = period + " (" + (++index) + ")";
            dates.get(date).set(key,cell);
            cell.dataset.row = key;
            if (!periods.has(key) || start < periods.get(key)) periods.set(key,start);
        }
        const ordered = [...periods.keys()].sort((a,b)=>periods.get(a).localeCompare(periods.get(b)));
        const month = (date,offset=0) => new Date(Date.UTC(date.getUTCFullYear(),date.getUTCMonth()+offset,1));
        const dayLabel = date => (date.getUTCMonth()+1) + "/" + date.getUTCDate();
        const timeRange = ({start,end}) => start && end ? start+"–"+end : translate("時間未設定");
        function details(cell) {
            const {date,period,lesson,subject,credit} = cell.dataset;
            const name = cell.textContent;
            const label = [translate(lesson),subject !== name && subject].filter(Boolean).join(" · ");
            const counted = credit === "excluded" ? translate("集計対象外")
                : credit === "1" ? translate("認定1コマ") : credit === "0" ? translate("認定0コマ") : "";
            const title = period===name ? translate(period) : translate(period)+"  "+name;
            return [date+"  "+timeRange(cell.dataset),title,label,[cell.dataset.label,counted].filter(Boolean).join(" · ")];
        }
        function drawGrid(first,last,weekday) {
            const days = [];
            for(let d=first;d<=last;d=plus(d,1)) days.push(d);
            const scroll = make("div",null,"heat-scroll");
            const grid = make("div",null,"heat-grid");
            grid.style.setProperty("--days",days.length);
            grid.append(make("span",translate("時限")));
            const headers = new Map();
            for(const d of days) {
                const header = make("button",String(d.getUTCDate()));
                if (scale!=="year") header.append(make("small",weekday.format(d)));
                header.type = "button";
                header.dataset.drill = iso(d);
                header.setAttribute("aria-label",iso(d)+" "+weekday.format(d)+" "+translate("日別で表示"));
                header.disabled = scale === "day";
                header.tabIndex = -1;
                if (iso(d)===root.dataset.today) header.setAttribute("aria-current","date");
                headers.set(header.dataset.drill,header);
                grid.append(header);
            }
            let firstCell;
            for (const period of ordered) {
                const row = make("span",translate(period));
                grid.append(row);
                for (const d of days) {
                    const cell = dates.get(iso(d))?.get(period);
                    if (!cell || (filter && cell.dataset.kind!==filter)) { grid.append(make("i")); continue; }
                    axes.set(cell,[row,headers.get(cell.dataset.date)]);
                    if (scale==="day") cell.dataset.time=timeRange(cell.dataset);
                    cell.dataset.label = kinds.get(cell.dataset.kind).querySelector("span").textContent;
                    cell.setAttribute("aria-label",details(cell).filter(Boolean).join("　"));
                    if (!firstCell || Math.abs(new Date(cell.dataset.date)-anchor)<Math.abs(new Date(firstCell.dataset.date)-anchor)) firstCell=cell;
                    cell.setAttribute("aria-pressed","false");
                    cell.tabIndex = -1;
                    grid.append(cell);
                }
            }
            if (firstCell) firstCell.tabIndex=0;
            const target = filter ? firstCell?.dataset.date : iso(anchor);
            const day = grid.querySelector('[data-drill="'+target+'"]') || grid.querySelector("[data-drill]");
            if (!day.disabled) day.tabIndex=0;
            scroll.append(grid);
            return scroll;
        }
        function render() {
            clearSelection();
            axes.clear();
            const english = document.documentElement.lang==="en";
            const monthName = new Intl.DateTimeFormat(english?"en":"ja",{month:"short",timeZone:"UTC"});
            const weekday = new Intl.DateTimeFormat(english?"en":"ja",{weekday:english?"narrow":"short",timeZone:"UTC"});
            let first = anchor, last = anchor;
            if (scale === "week") {
                first = plus(anchor,-((anchor.getUTCDay()+6)%7));
                last = plus(first,6);
            }
            if (scale === "month") {
                first = month(anchor);
                last = plus(month(anchor,1),-1);
            }
            if (scale === "year") { first = begin; last = end; }
            if (first<begin) first=begin;
            if (last>end) last=end;
            root.querySelector("output").textContent = scale==="year" ? translate(year+"年度") :
                scale==="month" ? english ? monthName.format(first)+" "+first.getUTCFullYear() : first.getUTCFullYear()+"年"+monthName.format(first) :
                scale==="week" ? dayLabel(first)+" 〜 "+dayLabel(last) : iso(first);
            for(const button of choices) {
                button.setAttribute("aria-pressed",String(scale===button.dataset.scale));
                button.classList.toggle("tab-active",scale===button.dataset.scale);
            }
            for(const button of root.querySelectorAll("[data-move]")) {
                button.hidden = scale==="year";
                button.disabled = button.dataset.move==="-1" ? first<=begin : last>=end;
            }
            root.dataset.anchor = iso(anchor);
            const counts = new Map();
            const from = iso(first), through = iso(last);
            for (const {dataset:{date,kind}} of data) {
                if (date>=from && date<=through) counts.set(kind,(counts.get(kind) || 0)+1);
            }
            for (const [kind,button] of kinds) {
                button.setAttribute("aria-pressed",String(filter===kind));
                button.querySelector("b").textContent=counts.get(kind) || 0;
            }
            result.hidden = !filter;
            if (filter) {
                const label = kinds.get(filter).querySelector("span").textContent;
                result.querySelector("span").textContent = label+" · "+(counts.get(filter) || 0)+" / "+
                    [...counts.values()].reduce((sum,n)=>sum+n,0)+" "+translate("コマ");
            }
            const empty = root.querySelector(".heat-empty");
            empty.hidden = !!counts.size;
            body.hidden = !counts.size || !!filter && !counts.has(filter);
            body.dataset.zoom = scale;
            body.replaceChildren();
            if (body.hidden) {
                if (counts.size) result.querySelector("span").textContent = translate("この期間に該当する出欠はありません。");
                body.dispatchEvent(new CustomEvent("attendance:render",{bubbles:true}));
                return;
            }
            if (scale==="year") {
                for(let i=0;i<12;i++) {
                    const start=month(begin,i);
                    const box=make("div");
                    const title=make("button",monthName.format(start),"heat-month");
                    title.type="button";
                    title.dataset.drill=iso(start);
                    const grid=drawGrid(start,plus(month(start,1),-1),weekday);
                    if (!grid.querySelector("[data-date]") && filter) continue;
                    box.append(title,grid);
                    body.append(box);
                }
            } else body.append(drawGrid(first,last,weekday));
            for (const scroll of body.querySelectorAll(".heat-scroll")) {
                const marker = scroll.querySelector('[data-drill][tabindex="0"]');
                if (marker) scroll.scrollLeft = marker.offsetLeft - scroll.clientWidth / 2;
            }
            body.dispatchEvent(new CustomEvent("attendance:render",{bubbles:true}));
        }
        function show(cell) {
            if (!cell || current===cell) return;
            clearSelection();
            current=cell;
            for (const label of axes.get(cell)) label.classList.add("heat-axis-active");
            cell.parentElement.querySelector('[data-date][tabindex="0"]')?.setAttribute("tabindex","-1");
            cell.tabIndex = 0;
            cell.setAttribute("aria-pressed","true");
            info.dataset.kind = cell.dataset.kind;
            const [when,what,lesson,status] = details(cell);
            info.replaceChildren(make("span",when),make("strong",what));
            if (lesson) info.append(make("span",lesson));
            info.append(make("b",status,"tone-chip"));
            info.hidden=false;
            info.showPopover?.();
            const slot=cell.getBoundingClientRect();
            const bounds=content?.getBoundingClientRect() ?? {top:0,bottom:innerHeight};
            const {width,height}=info.getBoundingClientRect();
            const left=Math.min(innerWidth-width-8,Math.max(8,slot.x+(slot.width-width)/2));
            const above=slot.top-height-8;
            const top=above>=bounds.top ? above : Math.max(8,Math.min(slot.bottom+8,bounds.bottom-height-8));
            info.style.left=left+"px";
            info.style.top=top+"px";
        }
        root.addEventListener("click",event=>{
            const button=event.target.closest("button");
            if (!button) return;
            const {scale:choice,move,drill,date,kind} = button.dataset;
            if (date) { anchor=new Date(date); root.dataset.anchor=date; show(button); return; }
            const resetTarget = button.hasAttribute("data-reset-kind") && kinds.get(filter);
            if (kind || button.hasAttribute("data-reset-kind")) filter=filter===kind?undefined:kind;
            else if (drill) { anchor=new Date(drill); scale=button.classList.contains("heat-month")?"month":"day"; }
            else if (choice) scale=choice;
            else if (move) {
                if (scale==="month") {
                    const next=month(anchor,Number(move));
                    anchor=plus(next,Math.min(anchor.getUTCDate(),plus(month(next,1),-1).getUTCDate())-1);
                } else anchor=plus(anchor,Number(move)*(scale==="week"?7:1));
                if (anchor<begin) anchor=begin;
                if (anchor>end) anchor=end;
            } else return;
            render();
            if (drill) choices.find(c=>c.dataset.scale===scale).focus();
            if (resetTarget) resetTarget.focus();
        });
        body.addEventListener("pointerover",e=>{
            if (e.pointerType==="mouse") show(e.target.closest("[data-date]"));
        });
        body.addEventListener("pointerout",e=>{
            if (e.pointerType==="mouse" && e.target===current) clearSelection();
        });
        body.addEventListener("focusin",e=>{
            if (e.target.matches(".heat-grid [data-drill]")) {
                e.target.parentElement.querySelector('[data-drill][tabindex="0"]')?.setAttribute("tabindex","-1");
                e.target.tabIndex=0;
            }
            show(e.target.closest("[data-date]"));
        });
        body.addEventListener("focusout",clearSelection);
        body.addEventListener("scroll",()=>{
            if (current!==document.activeElement || !current?.matches(":focus-visible")) clearSelection();
        },true);
        root.addEventListener("attendance:dismiss",clearSelection);
        root.addEventListener("attendance:language",render);
        body.addEventListener("keydown",e=>{
            if (e.key === "Escape") { clearSelection(); return; }
            if (!e.target.matches(".heat-grid button")) return;
            const delta = {ArrowLeft:-1,ArrowRight:1,ArrowUp:-1,ArrowDown:1}[e.key];
            if (!delta && e.key!=="Home" && e.key!=="End") return;
            e.preventDefault();
            const vertical=e.key==="ArrowUp" || e.key==="ArrowDown";
            const grid=e.target.parentElement;
            const {row,date,drill}=e.target.dataset;
            const candidates = [...grid.querySelectorAll("button:enabled")].filter(c=>vertical
                ? (c.dataset.date || c.dataset.drill)===(date || drill) : c.dataset.row===row);
            const next=e.key==="Home" ? candidates[0] : e.key==="End" ? candidates.at(-1)
                : candidates[candidates.indexOf(e.target)+delta];
            if (next) {
                next.scrollIntoView({block:"nearest",inline:"nearest"});
                next.focus({preventScroll:true});
            }
        });
        render();
    }

    function subjectFilters(root) {
        const query = root.querySelector("[data-subject-query]");
        if (!query) return;
        const order = root.querySelector("[data-subject-order]");
        const empty = root.querySelector(".subject-empty");
        const plots = root.querySelector(".subject-plots");
        const cards = [...plots.querySelectorAll("article")];
        const normalize = value => value.trim().normalize("NFKC").toLowerCase();
        function search() {
            const keyword = normalize(query.value);
            for (const card of cards) card.hidden = !normalize(card.querySelector("h3").textContent).includes(keyword);
            empty.hidden = cards.some(card=>!card.hidden);
        }
        function sort() {
            cards.sort(({dataset:a},{dataset:b})=>{
                // 算出対象外は0%や基準未満の科目と区別し、末尾に置く。
                if (order.value==="rate") return (a.rate || Infinity)-(b.rate || Infinity) || a.position-b.position;
                if (order.value==="absence") return b.absence-a.absence || a.position-b.position;
                return a.position-b.position;
            });
            plots.append(...cards);
        }
        query.addEventListener("input",search);
        order.addEventListener("change",sort);
        root.querySelector("[data-subject-reset]").addEventListener("click",()=>{
            query.value="";
            search();
            query.focus();
        });
        search();
        sort();
    }

    function signalHeat(type) {
        document.querySelector(".heat")?.dispatchEvent(new Event("attendance:"+type));
    }
    window.addEventListener("campus:languagechange",()=>signalHeat("language"));
    window.addEventListener("resize",()=>signalHeat("dismiss"));
    document.addEventListener("scroll",e=>{
        if (e.target===document || e.target.matches?.(".dashboard-content")) signalHeat("dismiss");
    },true);
    document.addEventListener("pointerdown",e=>{
        if (!e.target.closest(".heat [data-date]")) signalHeat("dismiss");
    });
    document.addEventListener("keydown",e=>{
        if (e.key==="Escape") signalHeat("dismiss");
    });
    document.addEventListener("htmx:beforeHistorySave",()=>signalHeat("dismiss"));

    // 合格証を確認した合格だけを取得として扱う。区分を戻した場合に備え、入力値は消さない。
    function qualificationFields(form) {
        const {result, checked, exam, acquired, expiry, expires} = form.elements;
        const pass = result.value === "PASSED";
        const verified = pass && checked.checked;
        acquired.disabled = !verified;
        acquired.required = expiry.required = verified;
        acquired.min = exam.value;
        expires.disabled = expiry.value !== "LIMITED";
        expires.required = verified && !expires.disabled;
        expires.min = verified ? acquired.value : "";
        form.querySelector("[data-unverified]").hidden = !pass || verified;
    }
    // 貼り付けた文面を切り捨てず、範囲内に戻るまで送信を止める。textarea.value の改行は LF。
    function checkAttendanceNote(form) {
        const note = form.elements.note;
        const invalid = note.value.length > 2000 || note.value.split("\n").length > 40;
        note.setCustomValidity(invalid ? form.querySelector("#attendance-note-limit").textContent : "");
        note.setAttribute("aria-invalid", String(invalid));
    }
    function checkAttendanceNotes() {
        document.querySelectorAll("[data-attendance-report]").forEach(checkAttendanceNote);
    }
    window.addEventListener("campus:languagechange", checkAttendanceNotes);
    window.addEventListener("pageshow", checkAttendanceNotes);
    document.addEventListener("input", ({target}) => {
        const form = target.form;
        if (!form) return;
        if (form.matches("[data-qualification-edit]") && target.name !== "remarks") qualificationFields(form);
        if (form.matches("[data-check-target]") && target.name !== "confirmed") form.elements.confirmed.checked = false;
        if (form.matches("[data-attendance-report]") && target.name === "from") form.elements.through.min = target.value;
        if (form.matches("[data-attendance-report]") && target.name === "note") checkAttendanceNote(form);
    });
    function init() {
        document.querySelectorAll("[data-qualification-edit]").forEach(qualificationFields);
        document.querySelectorAll("[data-attendance-report]").forEach(form => {
            form.elements.through.min = form.elements.from.value;
            checkAttendanceNote(form);
        });
        document.querySelectorAll(".heat, .learning .subjects").forEach(el=>{
            if (ready.has(el)) return;
            ready.add(el);
            if (el.matches(".heat")) heatmap(el);
            if (el.matches(".subjects")) subjectFilters(el);
        });
    }
    document.addEventListener("htmx:afterSettle",init);
    document.addEventListener("htmx:historyRestore",init);
    init();
})();

window.dashboardMotion?.(".cert-browser", root => {
    let previous, scene;
    function reveal() {
        const rows = [...root.querySelectorAll(".cert-timeline [data-exam]:not([hidden])")].slice(0, 4);
        // 検索語の入力中、同じ履歴に対して演出を繰り返さない。
        if (previous && previous.length === rows.length && rows.every((row, i) => row === previous[i])) return;
        previous = rows;
        scene?.revert();
        scene = gsap.timeline({defaults:{ease:"power2.out", clearProps:"transform,opacity"}});
        if (!rows.length) scene.from(root.querySelector("[data-exam-empty]"), {y:4, opacity:.8, duration:.16});
        rows.forEach((row, index) => {
            const at = index * .045;
            scene.from(row.querySelector(".cert-pin"), {scale:.62, duration:.15}, at)
                .from(row.querySelector(".cert-record"), {y:5, opacity:.78, duration:.2}, at + .025)
                .from(row.querySelector(".cert-seal"), {scale:.92, duration:.22}, at + .045)
                .from(row.querySelector(".seal-symbol"), {opacity:.48, duration:.15}, at + .12);
        });
    }
    root.addEventListener("qualifications:filter", reveal);
    reveal();
    return () => {
        root.removeEventListener("qualifications:filter", reveal);
        scene?.revert();
    };
});

window.dashboardMotion?.(".grade-sheet", root => {
    // 得点・平均・偏差値の座標を保ち、比較線の太さと数値の順に注意を促す。
    const playing = new Set();
    const observer = new IntersectionObserver(entries => {
        for (const {target, isIntersecting} of entries) {
            if (!isIntersecting) continue;
            observer.unobserve(target);
            const spans = target.querySelectorAll(".grade-axis .grade-span");
            if (!spans.length) continue;
            const scene = gsap.timeline({defaults:{ease:"power2.out"}, onComplete:() => playing.delete(scene)});
            playing.add(scene);
            scene.from(spans, {strokeWidth:1.5, duration:.23, clearProps:"strokeWidth"})
                .from(target.querySelectorAll(".grade-point"), {strokeWidth:4, duration:.18, clearProps:"strokeWidth"}, .04)
                .from(target.querySelectorAll(".grade-difference, .grade-ranking > div"), {
                    y:3, opacity:.75, duration:.17, stagger:.035, clearProps:"transform,opacity"
                }, .075);
        }
    });
    root.querySelectorAll('[data-animate="grade-row"][data-state="PUBLIC"]').forEach(row => observer.observe(row));
    return () => {
        observer.disconnect();
        observer.takeRecords();
        for (const scene of playing) scene.revert();
    };
});

window.dashboardMotion?.(".heat", root => {
    const body = root.querySelector(".heat-body");
    const info = root.querySelector(".heat-info");
    let period, tooltip;
    function update() {
        period?.revert();
        // 時限の座標を保つ。年間表示でも全マスを個別に動かさない。
        period = gsap.timeline({defaults:{ease:"power2.out", clearProps:"transform,opacity"}})
            .from(root.querySelector("output"), {y:3, opacity:.7, duration:.14})
            .from(body, {opacity:.76, duration:.16}, 0);
    }
    function hint() {
        tooltip?.revert();
        if (!info.hidden) tooltip = gsap.from(info, {
            y:2, opacity:.82, duration:.1, ease:"power2.out", clearProps:"transform,opacity"
        });
    }
    body.addEventListener("attendance:render", update);
    info.addEventListener("toggle", hint);
    if (body.childElementCount) update();
    return () => {
        body.removeEventListener("attendance:render", update);
        info.removeEventListener("toggle", hint);
        period?.revert();
        tooltip?.revert();
    };
});

window.dashboardMotion?.(".subject-plots", root => {
    const scenes = new Set();
    const visible = new IntersectionObserver(entries => {
        for (const {target, isIntersecting} of entries) {
            if (!isIntersecting) continue;
            visible.unobserve(target);
            const bars = target.querySelectorAll(".plot-earned, .plot-room");
            if (!bars.length) continue;
            // 横幅は常に実数を示す。予測の三角印には座標を指定した transform 属性がある。
            const marker = target.querySelector(".plot-projection");
            const need = target.querySelector(".attendance-need");
            const scene = gsap.timeline({defaults:{ease:"power2.out"}, onComplete:() => scenes.delete(scene)});
            scenes.add(scene);
            scene.from(bars, {scaleY:.35, transformOrigin:"center center", duration:.26, clearProps:"transform,transformOrigin"});
            if (marker) scene.from(marker, {opacity:.4, duration:.16, clearProps:"opacity"}, .1);
            if (need) scene.from(need, {y:4, opacity:.78, duration:.19, clearProps:"transform,opacity"}, .12);
        }
    });
    root.querySelectorAll('[data-animate="attendance-subject"]').forEach(card => visible.observe(card));
    return () => {
        visible.disconnect();
        visible.takeRecords();
        for (const scene of scenes) scene.revert();
    };
});
