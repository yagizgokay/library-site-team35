// LIB-79 check of the title page (CR-04, report Figure 11): screenshots with sideways scrolling at 1366x768 and
// 375x812 and text contrast, the same checks as the LIB-73 UI check. The helpers below are copied from ui-check.mjs
// (LIB-73) so that the LIB-73 evidence stays unchanged.
//
// Needs Node 22 (built-in WebSocket) and Google Chrome; nothing is downloaded.
//   BASE_URL=http://localhost:18079 SEED_PASSWORD=... node docs/evidence/ui/title-page-check.mjs
// Data: seed data plus docs/requirements/client-sessions/session-2-demo-data.sql (SEED-0001 lent to student1,
// SEED-0011, the only copy of Synthetic Discrete Mathematics, lent to student2 and overdue).



import { spawn } from 'node:child_process';
import { mkdtempSync, mkdirSync, readFileSync, writeFileSync, existsSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL ?? 'http://localhost:18079';
const PASSWORD = process.env.SEED_PASSWORD;
const CHROME = process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const OUT = dirname(fileURLToPath(import.meta.url));
const SHOTS = join(OUT, 'screenshots');
const debug = (...args) => process.env.DEBUG && console.log('  ', ...args);
if (!PASSWORD) throw new Error('Set SEED_PASSWORD to the password the app was seeded with');
mkdirSync(SHOTS, { recursive: true });

const SIZES = [
    { name: '1366x768', width: 1366, height: 768, mobile: false },
    { name: '375x812', width: 375, height: 812, mobile: true },
];

// ---- a minimal DevTools Protocol client ------------------------------------------------------

const profile = mkdtempSync(join(tmpdir(), 'lib79-chrome-'));
const chrome = spawn(CHROME, ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profile}`,
    '--no-first-run', '--no-default-browser-check', '--hide-scrollbars', '--force-color-profile=srgb',
    // A Turkish browser, as the library's users have; it caught a locale bug in a label class name.
    '--lang=tr-TR', '--accept-lang=tr-TR,tr', 'about:blank'],
    { stdio: 'ignore' });

async function devtoolsUrl() {
    const file = join(profile, 'DevToolsActivePort');
    for (let i = 0; i < 100 && !existsSync(file); i++) await new Promise(r => setTimeout(r, 100));
    const [port, path] = readFileSync(file, 'utf8').trim().split('\n');
    return `ws://127.0.0.1:${port}${path}`;
}

const ws = new WebSocket(await devtoolsUrl());
await new Promise((resolve, reject) => { ws.onopen = resolve; ws.onerror = reject; });
let nextId = 1;
const pending = new Map();
const listeners = [];
ws.onmessage = ({ data }) => {
    const msg = JSON.parse(data);
    if (msg.id && pending.has(msg.id)) {
        const { resolve, reject } = pending.get(msg.id);
        pending.delete(msg.id);
        msg.error ? reject(new Error(JSON.stringify(msg.error))) : resolve(msg.result);
    } else if (msg.method) {
        for (const l of [...listeners]) l(msg);
    }
};
function send(method, params = {}, sessionId) {
    const id = nextId++;
    ws.send(JSON.stringify({ id, method, params, sessionId }));
    return new Promise((resolve, reject) => pending.set(id, { resolve, reject }));
}
function once(sessionId, method, ms = 15000) {
    return new Promise((resolve, reject) => {
        const timer = setTimeout(() => {
            listeners.splice(listeners.indexOf(l), 1);
            reject(new Error(`No ${method} within ${ms} ms`));
        }, ms);
        const l = msg => {
            if (msg.sessionId === sessionId && msg.method === method) {
                listeners.splice(listeners.indexOf(l), 1);
                clearTimeout(timer);
                resolve(msg.params);
            }
        };
        listeners.push(l);
    });
}

/** A browser tab in its own cookie jar, so each user keeps their own session. */
async function newTab() {
    const { browserContextId } = await send('Target.createBrowserContext');
    const { targetId } = await send('Target.createTarget', { url: 'about:blank', browserContextId });
    const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
    await send('Page.enable', {}, sessionId);
    await send('Runtime.enable', {}, sessionId);
    const tab = {
        sessionId,
        async size(s) {
            await send('Emulation.setDeviceMetricsOverride',
                { width: s.width, height: s.height, deviceScaleFactor: 1, mobile: s.mobile }, sessionId);
        },
        async eval(expression) {
            const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true }, sessionId);
            if (r.exceptionDetails) throw new Error(r.exceptionDetails.text + ' ' + expression);
            return r.result.value;
        },
        async open(path) {
            debug('open', sessionId.slice(0, 6), path);
            await send('Page.bringToFront', {}, sessionId);
            const loaded = once(sessionId, 'Page.loadEventFired');
            const nav = await send('Page.navigate', { url: BASE + path }, sessionId);
            debug('navigated', JSON.stringify(nav));
            await loaded.catch(async e => {
                debug('state', await tab.eval('location.href + " " + document.readyState + " " + JSON.stringify(performance.getEntriesByType("resource").map(e => [e.name, Math.round(e.duration), e.responseStatus]))'));
                throw e;
            });
        },
        /** Runs script that submits a form or follows a link, and waits for the next page. */
        async go(script) {
            debug('go', sessionId.slice(0, 6), script.slice(0, 80));
            await send('Page.bringToFront', {}, sessionId);
            const loaded = once(sessionId, 'Page.loadEventFired');
            // Deferred, so the evaluation returns before the page it runs in goes away.
            await tab.eval(`setTimeout(() => { ${script} }, 0); true`);
            await loaded;
        },
        async key(key) {
            const codes = { Tab: 9, Enter: 13 };
            const base = { key, code: key, windowsVirtualKeyCode: codes[key], nativeVirtualKeyCode: codes[key] };
            await send('Input.dispatchKeyEvent', { type: 'keyDown', ...base, ...(key === 'Enter' ? { text: '\r' } : {}) }, sessionId);
            await send('Input.dispatchKeyEvent', { type: 'keyUp', ...base }, sessionId);
        },
        async type(text) {
            await send('Input.insertText', { text }, sessionId);
        },
        async shot(file) {
            const h = await tab.eval('Math.ceil(document.documentElement.scrollHeight)');
            const w = await tab.eval('document.documentElement.clientWidth');
            const { data } = await send('Page.captureScreenshot',
                { format: 'png', captureBeyondViewport: true, clip: { x: 0, y: 0, width: w, height: h, scale: 1 } }, sessionId);
            writeFileSync(join(SHOTS, file), Buffer.from(data, 'base64'));
        },
    };
    return tab;
}

// ---- checks run inside the page ------------------------------------------------------------

const OVERFLOW = `({ scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth,
    scrollsSideways: document.documentElement.scrollWidth > document.documentElement.clientWidth })`;

// Contrast of every visible text against the background behind it (WCAG 2.1 relative luminance).
const CONTRAST = `(() => {
    const parse = c => { const m = c.match(/rgba?\\(([^)]+)\\)/); if (!m) return null;
        const p = m[1].split(/[\\s,\\/]+/).filter(Boolean).map(Number); return { r: p[0], g: p[1], b: p[2], a: p.length > 3 ? p[3] : 1 }; };
    const blend = (top, under) => ({ r: top.r * top.a + under.r * (1 - top.a), g: top.g * top.a + under.g * (1 - top.a),
        b: top.b * top.a + under.b * (1 - top.a), a: 1 });
    const lum = ({ r, g, b }) => { const f = v => { v /= 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
        return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b); };
    const behind = el => { const layers = [];
        for (let e = el; e; e = e.parentElement) { const c = parse(getComputedStyle(e).backgroundColor);
            if (c && c.a > 0) { layers.push(c); if (c.a >= 1) break; } }
        let base = { r: 255, g: 255, b: 255, a: 1 };
        for (let i = layers.length - 1; i >= 0; i--) base = blend(layers[i], base);
        return base; };
    const hex = c => '#' + [c.r, c.g, c.b].map(v => Math.round(v).toString(16).padStart(2, '0')).join('');
    const out = []; const seen = new Set();
    const walk = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    while (walk.nextNode()) {
        const node = walk.currentNode; const el = node.parentElement;
        if (!node.textContent.trim() || seen.has(el) || el.closest('script,style,option')) continue;
        seen.add(el);
        const cs = getComputedStyle(el); const box = el.getBoundingClientRect();
        if (cs.visibility === 'hidden' || box.width === 0 || box.height === 0) continue;
        const bg = behind(el); let fg = parse(cs.color); if (fg.a < 1) fg = blend(fg, bg);
        const a = lum(fg), b = lum(bg);
        out.push({ text: node.textContent.trim().replace(/\\s+/g, ' ').slice(0, 50), color: hex(fg), background: hex(bg),
            ratio: Math.round((Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05) * 100) / 100 });
    }
    return out; })()`;

const FOCUSED = `(() => { const el = document.activeElement; const cs = getComputedStyle(el);
    return { element: el.tagName.toLowerCase() + (el.id ? '#' + el.id : ''),
        name: (el.getAttribute('aria-label') || el.innerText || el.labels?.[0]?.innerText || '').trim().replace(/\\s+/g, ' ').slice(0, 40),
        outline: cs.outlineStyle + ' ' + cs.outlineWidth + ' ' + cs.outlineColor,
        visible: cs.outlineStyle !== 'none' && parseFloat(cs.outlineWidth) >= 2 }; })()`;

// ---- steps a user takes --------------------------------------------------------------------

const fill = (id, value) => `document.getElementById(${JSON.stringify(id)}).value = ${JSON.stringify(value)};`;
const submitForm = action => `document.querySelector('form[action="${action}"]').requestSubmit();`;

async function signIn(tab, username) {
    await tab.open('/login');
    await tab.go(fill('username', username) + fill('password', PASSWORD) + submitForm('/login'));
}

async function lend(desk, barcode, username) {
    await desk.open('/librarian/desk');
    await desk.go(fill('lend-barcode', barcode) + fill('lend-username', username) + submitForm('/librarian/desk/lend/preview'));
    await desk.go(submitForm('/librarian/desk/lend'));
}

async function reserve(member, isbn, query) {
    await member.open('/catalogue?q=' + encodeURIComponent(query));
    await member.go(`[...document.querySelectorAll('form[action="/catalogue/reserve"]')]
        .find(f => f.isbn.value === ${JSON.stringify(isbn)}).requestSubmit();`);
}

const results = { baseUrl: BASE, checkedAt: new Date().toISOString(), views: [] };

/** Records one view at both sizes: screenshot, sideways scrolling and contrast. */
async function record(tab, name, description) {
    const view = { name, description, path: await tab.eval('location.pathname + location.search'), sizes: {} };
    for (const size of SIZES) {
        await tab.size(size);
        await new Promise(r => setTimeout(r, 150));
        const file = `${name}-${size.name}.png`;
        await tab.shot(file);
        const contrast = await tab.eval(CONTRAST);
        const lowest = contrast.reduce((min, t) => (t.ratio < min.ratio ? t : min), { ratio: Infinity });
        view.sizes[size.name] = { screenshot: 'screenshots/' + file, ...(await tab.eval(OVERFLOW)),
            textsChecked: contrast.length, lowestContrast: lowest, below45: contrast.filter(t => t.ratio < 4.5) };
    }
    await tab.size(SIZES[0]);
    results.views.push(view);
    console.log(name, Object.entries(view.sizes).map(([s, v]) =>
        `${s}: sideways=${v.scrollsSideways} lowest=${v.lowestContrast.ratio} below4.5=${v.below45.length}`).join(' | '));
}

const read = `({ heading: document.querySelector('h1')?.textContent ?? null,
    facts: [...document.querySelectorAll('.title-facts div')].map(d => d.innerText.replace(/\\s+/g, ' ')),
    copies: [...document.querySelectorAll('tbody tr')].map(r => r.innerText.replace(/\\s+/g, ' ')),
    reserveButton: document.querySelector('form[action="/catalogue/reserve"] button') !== null,
    status: document.querySelector('[role=status], [role=alert]')?.textContent ?? null })`;

try {
    const tab = await newTab();
    await tab.size(SIZES[0]);
    await signIn(tab, 'student1');
    results.pages = {};

    await tab.open('/catalogue');
    results.catalogueLinks = await tab.eval(`[...document.querySelectorAll('td.title a')].map(a => a.getAttribute('href'))`);
    await record(tab, '23-catalogue-title-links', 'Catalogue list: each title links to its page (LIB-79)');

    await tab.go(`document.querySelector('a[href="/catalogue/9780000001001"]').click();`);
    results.pages.someOnShelf = { path: await tab.eval('location.pathname'), ...(await tab.eval(read)) };
    await record(tab, '24-title-page-on-shelf', 'Title page: one copy on loan, two on the shelf (LIB-79, Figure 11)');

    await tab.open('/catalogue/9780000001006');
    results.pages.noneOnShelf = await tab.eval(read);
    await record(tab, '25-title-page-reserve', 'Title page: no copy on the shelf, next due date and Reserve (LIB-79, Figure 11)');

    await tab.go(`document.querySelector('form[action="/catalogue/reserve"]').requestSubmit();`);
    results.pages.afterReserve = { path: await tab.eval('location.pathname'), ...(await tab.eval(read)) };
    await record(tab, '26-title-page-reserved', 'Reserving from the title page returns to it with the queue position (LIB-79)');

    await tab.open('/catalogue/9780000009999');
    results.pages.unknown = await tab.eval(`({ heading: document.querySelector('h1')?.textContent ?? null })`);
    await record(tab, '27-title-page-unknown', 'An unknown ISBN shows the 404 page (LIB-79)');

    const all = results.views.flatMap(v => Object.values(v.sizes));
    results.summary = {
        views: results.views.length,
        screenshots: all.length,
        anyPageScrollsSideways: all.some(s => s.scrollsSideways),
        textsBelow45: all.reduce((n, s) => n + s.below45.length, 0),
        lowestContrast: Math.min(...all.map(s => s.lowestContrast.ratio)),
    };
    writeFileSync(join(OUT, 'title-page-results.json'), JSON.stringify(results, null, 2) + '\n');
    console.log(JSON.stringify({ catalogueLinks: results.catalogueLinks, pages: results.pages, ...results.summary }, null, 2));
} catch (error) {
    console.error('Title page check failed:', error);
    process.exitCode = 1;
} finally {
    ws.close();
    const exited = new Promise(resolve => chrome.once('exit', resolve));
    chrome.kill();
    await exited;
    try { rmSync(profile, { recursive: true, force: true, maxRetries: 10, retryDelay: 300 }); } catch { }
}
