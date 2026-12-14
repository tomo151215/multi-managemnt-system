(() => {
    "use strict";
    const motion = matchMedia("(prefers-reduced-motion:no-preference)");
    const ready = new WeakSet();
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
        const clearSelection = () => {
            root.querySelector('[data-date][aria-pressed="true"]')?.setAttribute("aria-pressed","false");
            delete info.dataset.kind;
            info.textContent = "マスを選ぶと授業の詳細が表示されます。";
        };
        const body = root.querySelector(".heat-body");
        const info = root.querySelector(".heat-info");
        const choices = [...root.querySelectorAll("[data-scale]")];
        const dates = new Map();
        const periods = new Map();
        let scale = "month";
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
            if (!periods.has(key) || start < periods.get(key)) periods.set(key,start);
        }
        const ordered = [...periods.keys()].sort((a,b)=>periods.get(a).localeCompare(periods.get(b)));
        const month = (date,offset=0) => new Date(Date.UTC(date.getUTCFullYear(),date.getUTCMonth()+offset,1));
        const dayLabel = date => (date.getUTCMonth()+1) + "/" + date.getUTCDate();
        function describe(cell) {
            const {date,period,start,end,kind} = cell.dataset;
            const status = root.querySelector('.heat-legend [data-kind="'+kind+'"]').textContent;
            return [date,period,start+"〜"+end,cell.textContent,status].join("　");
        }
        function drawGrid(first,last) {
            const days = [];
            for(let d=first;d<=last;d=plus(d,1)) days.push(d);
            const scroll = make("div",null,"heat-scroll");
            const grid = make("div",null,"heat-grid");
            grid.style.setProperty("--days",days.length);
            grid.append(make("span","時限"));
            for(const d of days) {
                const header = make("button",d.getUTCDate()+(scale==="month" || scale==="year" ? "" : "日"));
                header.type = "button";
                header.dataset.drill = iso(d);
                header.dataset.day = d.getUTCDate();
                header.setAttribute("aria-label",iso(d)+"の日別表示");
                header.disabled = scale === "day";
                if (iso(d)===iso(anchor)) header.setAttribute("aria-current","date");
                grid.append(header);
            }
            for (const period of ordered) {
                grid.append(make("span",period));
                for (const d of days) {
                    const cell = dates.get(iso(d))?.get(period);
                    if (!cell) { grid.append(make("i")); continue; }
                    cell.setAttribute("aria-label",describe(cell));
                    cell.dataset.label = root.querySelector('.heat-legend [data-kind="'+cell.dataset.kind+'"]').textContent;
                    cell.setAttribute("aria-pressed","false");
                    cell.tabIndex = -1;
                    grid.append(cell);
                }
            }
            scroll.append(grid);
            return scroll;
        }
        function render() {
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
            root.querySelector("output").textContent = scale==="year" ? year+"年度" :
                scale==="month" ? first.getUTCFullYear()+"年"+(first.getUTCMonth()+1)+"月" :
                scale==="week" ? dayLabel(first)+" 〜 "+dayLabel(last) : iso(first);
            for(const button of choices) {
                button.setAttribute("aria-pressed",String(scale===button.dataset.scale));
                button.classList.toggle("tab-active",scale===button.dataset.scale);
            }
            for(const button of root.querySelectorAll("[data-move]")) {
                button.disabled = button.dataset.move==="-1" ? first<=begin : last>=end;
            }
            body.dataset.zoom = scale;
            body.replaceChildren();
            if (scale==="year") {
                for(let i=0;i<12;i++) {
                    const start=month(begin,i);
                    const box=make("div");
                    const title=make("button",(start.getUTCMonth()+1)+"月","heat-month");
                    title.type="button";
                    title.dataset.drill=iso(start);
                    box.append(title,drawGrid(start,plus(month(start,1),-1)));
                    body.append(box);
                }
            } else body.append(drawGrid(first,last));
            const cells = [...body.querySelectorAll("[data-date]")];
            const initial = cells.find(cell=>cell.dataset.date===iso(anchor)) || cells[0];
            if (initial) initial.tabIndex=0;
            delete info.dataset.kind;
            const marker = body.querySelector("[aria-current=date]");
            if (marker) {
                const scroll = marker.closest(".heat-scroll");
                scroll.scrollLeft = marker.offsetLeft - scroll.offsetLeft - scroll.clientWidth / 2;
            }
            info.textContent = initial ? "マスを選ぶと授業の詳細が表示されます。" : "この期間の授業記録はありません。";
            if (motion.matches && window.gsap) {
                gsap.from(body.children,{opacity:.45,scale:.985,stagger:.016,duration:.3,ease:"power2.out",clearProps:"transform,opacity"});
            }
        }
        function show(cell) {
            if (!cell) return;
            const previous = body.querySelector('[aria-pressed="true"]');
            previous?.setAttribute("aria-pressed","false");
            body.querySelector('[data-date][tabindex="0"]')?.setAttribute("tabindex","-1");
            cell.tabIndex = 0;
            cell.setAttribute("aria-pressed","true");
            info.dataset.kind = cell.dataset.kind;
            info.textContent = describe(cell);
        }
        root.addEventListener("click",event=>{
            const button=event.target.closest("button");
            if (!button) return;
            const {scale:choice,move,drill,date} = button.dataset;
            if (date) { anchor=new Date(date); show(button); return; }
            if (drill) { anchor=new Date(drill); scale=button.classList.contains("heat-month")?"month":"day"; }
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
        });
        for (const type of ["pointerover","focusin"]) body.addEventListener(type,e=>show(e.target.closest("[data-date]")));
        body.addEventListener("keydown",e=>{
            if (e.key === "Escape") { clearSelection(); return; }
            if (!e.target.matches("[data-date]")) return;
            const delta = {ArrowLeft:-1,ArrowRight:1,ArrowUp:-1,ArrowDown:1}[e.key];
            if (!delta) return;
            e.preventDefault();
            const cells=[...body.querySelectorAll("[data-date]")];
            const row=e.key==="ArrowLeft" || e.key==="ArrowRight" ? "period" : "date";
            const candidates = cells.filter(c=>c.dataset[row]===e.target.dataset[row]);
            candidates[candidates.indexOf(e.target)+delta]?.focus();
        });
        render();
    }

    function init() {
        document.querySelectorAll(".heat, [data-fill], [data-exams]").forEach(el=>{
            if (ready.has(el)) return;
            ready.add(el);
            if (el.matches(".heat")) heatmap(el);
            if (el.matches("[data-fill]")) {
                el.style.transform = "scaleX("+Math.min(1,Math.max(0,Number(el.dataset.fill)/100))+")";
                if (motion.matches && window.gsap) gsap.from(el,{scaleX:0,duration:.6,ease:"power2.out"});
            }
            if (el.matches("[data-exams]") && motion.matches && window.gsap) {
                const rows = el.querySelectorAll("[data-exam]");
                if (rows.length) gsap.from(rows,{opacity:.5,y:6,duration:.36,stagger:{amount:.22},clearProps:"transform,opacity"});
            }
        });
    }
    document.addEventListener("htmx:afterSettle",init);
    document.addEventListener("htmx:historyRestore",init);
    init();
})();
