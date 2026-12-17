import "../../vendor/cally/cally.js";

// Keep the native controls as the form/validation contract, including HTMX events.
const pickers = new WeakMap();
let sequence = 0;
let reportingInvalid = false;
const selector = 'input[type="date"], input[type="datetime-local"]';

function enhance(input) {
    if (pickers.has(input) || !HTMLElement.prototype.showPopover) return;
    // HTMX history snapshots contain markup but no event listeners.
    if (input.parentElement.matches('[data-cally-field]')) {
        const stale = input.parentElement;
        stale.replaceWith(input);
        input.classList.remove('cally-native');
    }
    const datetime = input.type === 'datetime-local';
    const field = document.createElement('span');
    field.dataset.callyField = '';
    field.className = `cally-field${datetime ? ' cally-datetime' : ''}`;
    const button = document.createElement('button');
    button.type = 'button';
    button.className = input.className;
    button.classList.add('input', 'cally-trigger');
    const label = window.dashboardI18n?.source(input, 'aria-label') || input.getAttribute('aria-label')
        || [...input.labels].map(l => window.dashboardI18n?.sourceText(l) ?? l.textContent.trim()).join(' ') || '日付';
    button.dataset.noTranslate = '';
    button.setAttribute('aria-haspopup', 'dialog');
    button.setAttribute('aria-expanded', 'false');
    if (input.hasAttribute('aria-describedby')) button.setAttribute('aria-describedby', input.getAttribute('aria-describedby'));
    const popover = document.createElement('div');
    popover.id = `cally-popover-${++sequence}`;
    popover.setAttribute('popover', 'auto');
    popover.className = 'cally-popover dropdown bg-base-100 rounded-box shadow-lg';
    popover.setAttribute('role', 'dialog');
    button.setAttribute('popovertarget', popover.id);
    button.setAttribute('aria-controls', popover.id);
    popover.innerHTML = `<div class="cally-popover-tools"><label>年 <input type="number" class="input input-sm" min="1" max="9999" aria-label="表示年"></label><button type="button" class="btn btn-ghost btn-sm" data-clear>クリア</button></div>
        <calendar-date class="cally" locale="ja-JP">
          <svg aria-label="前の月" class="size-4" slot="previous" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15.75 19.5 8.25 12l7.5-7.5"/></svg>
          <svg aria-label="次の月" class="size-4" slot="next" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m8.25 4.5 7.5 7.5-7.5 7.5"/></svg>
          <calendar-month></calendar-month>
        </calendar-date><p class="cally-validation" role="alert"></p>`;
    const calendar = popover.querySelector('calendar-date');
    const year = popover.querySelector('input');
    // Calendar navigation must not participate in the surrounding form's validation.
    year.setAttribute('form', `${popover.id}-navigation`);
    const clear = popover.querySelector('[data-clear]');
    const error = popover.querySelector('[role=alert]');
    const time = datetime ? document.createElement('input') : null;
    if (time) {
        time.type = 'time';
        time.className = 'input w-full';
    }
    input.before(field);
    field.append(input, button);
    if (time) field.append(time);
    field.append(popover);
    input.classList.add('cally-native');
    input.tabIndex = -1;
    input.setAttribute('aria-hidden', 'true');

    let chosenDate = input.value.split('T')[0];
    let committing = false;
    function updateLabel() {
        const translate = value => window.dashboardI18n?.translate(value) ?? value;
        calendar.setAttribute('locale', document.documentElement.lang || 'ja');
        button.textContent = chosenDate ? chosenDate.replaceAll('-', '/') : translate('日付を選択');
        const required = input.required ? translate('（必須）') : '';
        const name = translate(label);
        popover.setAttribute('aria-label', name);
        button.setAttribute('aria-label', name + required + ' ' + button.textContent);
        if (time) {
            time.setAttribute('aria-label', window.dashboardI18n?.format('{0}の時刻', name) ?? name + 'の時刻');
            const incomplete = Boolean(chosenDate) !== Boolean(time.value);
            input.setCustomValidity(incomplete ? translate('日付と時刻を両方入力してください。') : '');
            if (error.textContent) error.textContent = input.validationMessage;
        }
    }
    function sync() {
        chosenDate = input.value.split('T')[0];
        calendar.value = chosenDate;
        calendar.min = input.min.split('T')[0];
        calendar.max = input.max.split('T')[0];
        button.disabled = input.disabled || input.readOnly;
        clear.hidden = input.required;
        if (time) {
            time.value = input.value.split('T')[1] || '';
            time.step = input.step || '60';
            time.disabled = button.disabled;
        }
        updateLabel();
        error.textContent = '';
        button.removeAttribute('aria-invalid');
    }
    function commit() {
        input.value = datetime ? (chosenDate && time.value ? `${chosenDate}T${time.value}` : '') : chosenDate;
        updateLabel();
        error.textContent = '';
        button.removeAttribute('aria-invalid');
        // Do not resync an incomplete datetime while the user is entering its other half.
        committing = true;
        try {
            input.dispatchEvent(new Event('input', { bubbles: true }));
            input.dispatchEvent(new Event('change', { bubbles: true }));
        } finally {
            committing = false;
        }
    }
    const resize = new ResizeObserver(position);
    function position() {
        if (!button.isConnected || !popover.matches(':popover-open')) return;
        const rect = button.getBoundingClientRect();
        const center = rect.left + (rect.width - popover.offsetWidth) / 2;
        const below = rect.bottom + 5;
        const above = rect.top - popover.offsetHeight - 5;
        const bottomLimit = innerHeight - popover.offsetHeight - 8;
        popover.style.left = `${Math.max(8, Math.min(center, innerWidth - popover.offsetWidth - 8))}px`;
        popover.style.top = `${Math.max(8, below <= bottomLimit ? below : above >= 8 ? above : bottomLimit)}px`;
    }
    function detach() {
        resize.disconnect();
        window.removeEventListener('resize', position);
        document.removeEventListener('scroll', position, true);
    }
    popover.addEventListener('toggle', () => {
        const open = popover.matches(':popover-open');
        button.setAttribute('aria-expanded', String(open));
        if (open && button.isConnected) {
            calendar.value = chosenDate;
            const current = chosenDate || new Date().toLocaleDateString('sv-SE', { timeZone: 'Asia/Tokyo' });
            calendar.focusedDate = current < calendar.min ? calendar.min :
                calendar.max && current > calendar.max ? calendar.max : current;
            year.value = calendar.focusedDate.slice(0, 4);
            year.min = calendar.min?.slice(0, 4) || '1000';
            year.max = calendar.max?.slice(0, 4) || '9999';
            resize.observe(popover);
            window.addEventListener('resize', position);
            document.addEventListener('scroll', position, true);
            position();
            requestAnimationFrame(() => {
                if (popover.matches(':popover-open')) calendar.focus({ preventScroll: true });
            });
        } else detach();
    });
    calendar.addEventListener('change', event => {
        event.stopPropagation();
        chosenDate = calendar.value;
        popover.hidePopover();
        (time || button).focus();
        commit();
    });
    calendar.addEventListener('focusday', e => { year.value = e.detail.getFullYear(); });
    year.addEventListener('change', () => {
        if (year.checkValidity() && year.value) calendar.focusedDate = `${year.value.padStart(4, '0')}-01-01`;
    });
    year.addEventListener('keydown', e => {
        if (e.key === 'Enter') { e.preventDefault(); year.dispatchEvent(new Event('change')); }
    });
    clear.addEventListener('click', () => {
        chosenDate = '';
        if (time) time.value = '';
        calendar.value = '';
        popover.hidePopover();
        button.focus();
        commit();
    });
    time?.addEventListener('change', commit);
    input.addEventListener('invalid', e => {
        e.preventDefault();
        error.textContent = input.validationMessage;
        button.setAttribute('aria-invalid', 'true');
        if (reportingInvalid) return;
        reportingInvalid = true;
        queueMicrotask(() => { reportingInvalid = false; });
        popover.showPopover();
        button.focus();
    });
    input.addEventListener('focus', () => button.focus());
    for (const event of ['input', 'change']) input.addEventListener(event, () => {
        if (!committing) sync();
    });
    const observer = new MutationObserver(sync);
    observer.observe(input, { attributes: true, attributeFilter: ['min', 'max', 'required', 'disabled', 'readonly', 'value', 'step'] });
    pickers.set(input, { sync, updateLabel, destroy() { detach(); observer.disconnect(); } });
    sync();
    window.dashboardI18n?.applyTo(popover);
}

function init() { document.querySelectorAll(selector).forEach(enhance); }
init();
window.addEventListener('campus:languagechange', () => {
    document.querySelectorAll(selector).forEach(input => pickers.get(input)?.updateLabel());
});
document.addEventListener('htmx:load', init);
document.addEventListener('htmx:historyRestore', init);
document.addEventListener('reset', e => setTimeout(() => {
    e.target.querySelectorAll(selector).forEach(input => {
        input.setCustomValidity('');
        pickers.get(input)?.sync();
    });
}));
document.addEventListener('htmx:beforeCleanupElement', e => {
    pickers.get(e.target)?.destroy();
    pickers.delete(e.target);
});
