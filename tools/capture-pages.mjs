// Captures d'écran des pages du site, de l'espace client, de l'espace de gestion et de l'espace livreur
// (Chrome sans interface, protocole DevTools).
// Usage : node tools/capture-pages.mjs [dossierSortie]   (application démarrée sur http://localhost:8080)
import {spawn} from 'node:child_process';
import {mkdirSync, writeFileSync, existsSync, rmSync} from 'node:fs';
import {join, resolve} from 'node:path';
import {tmpdir} from 'node:os';

const BASE = process.env.BASE_URL || 'http://localhost:8080';
const OUT = resolve(process.argv[2] || 'docs/captures');
const PORT = 9333;
const CHROME = [
    'C:/Program Files/Google/Chrome/Application/chrome.exe',
    'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
].find(existsSync);
if (!CHROME) {
    console.error('Chrome ou Edge introuvable.');
    process.exit(1);
}

mkdirSync(OUT, {recursive: true});
const profile = join(tmpdir(), 'koulwakel-capture-profile');
rmSync(profile, {recursive: true, force: true});
const browser = spawn(CHROME, ['--headless=new', `--remote-debugging-port=${PORT}`, `--user-data-dir=${profile}`,
    '--no-first-run', '--hide-scrollbars', '--lang=fr-FR', 'about:blank'], {stdio: 'ignore'});

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let target;
for (let i = 0; i < 50 && !target; i++) {
    await sleep(200);
    try {
        const list = await (await fetch(`http://127.0.0.1:${PORT}/json/list`)).json();
        target = list.find((t) => t.type === 'page');
    } catch { /* Chrome démarre */ }
}
const ws = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((r) => ws.addEventListener('open', r, {once: true}));
let seq = 0;
const pending = new Map();
const listeners = [];
ws.addEventListener('message', (event) => {
    const msg = JSON.parse(event.data);
    if (msg.id && pending.has(msg.id)) {
        const {resolve: ok, reject} = pending.get(msg.id);
        pending.delete(msg.id);
        msg.error ? reject(new Error(msg.error.message)) : ok(msg.result);
    } else if (msg.method) {
        listeners.forEach((l) => l(msg));
    }
});
const send = (method, params = {}) => new Promise((ok, reject) => {
    const id = ++seq;
    pending.set(id, {resolve: ok, reject});
    ws.send(JSON.stringify({id, method, params}));
});
const errors = [];
listeners.push((m) => {
    if (m.method === 'Runtime.exceptionThrown') {
        errors.push(m.params.exceptionDetails.exception?.description || m.params.exceptionDetails.text);
    }
    if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error') {
        errors.push(m.params.entry.text + ' ' + (m.params.entry.url || ''));
    }
});
await send('Page.enable');
await send('Runtime.enable');
await send('Log.enable');

const evaluate = async (expression) => (await send('Runtime.evaluate',
    {expression, awaitPromise: true, returnByValue: true})).result.value;

async function open(path) {
    const loaded = new Promise((r) => {
        const l = (m) => {
            if (m.method === 'Page.loadEventFired') {
                listeners.splice(listeners.indexOf(l), 1);
                r();
            }
        };
        listeners.push(l);
    });
    await send('Page.navigate', {url: BASE + path});
    await loaded;
    await evaluate('document.fonts.ready.then(() => true)');
    await sleep(400);
}

async function viewport(width, height, mobile) {
    await send('Emulation.setDeviceMetricsOverride', {width, height, deviceScaleFactor: 1, mobile});
}

// Pages de gestion : la fenêtre prend la hauteur de la page (le menu latéral, haut de 100vh, la couvre
// entièrement) et les graphiques sont redessinés sans animation, pour ne pas capturer une étape intermédiaire.
async function tallShot(name, width = 1440, height = 900) {
    await evaluate(`document.fonts.ready.then(() => true)`);
    const pageHeight = await evaluate('Math.min(document.documentElement.scrollHeight, 6000)');
    await viewport(width, pageHeight, false);
    await sleep(300);
    await evaluate(`(() => { if (window.Chart) Object.values(Chart.instances).forEach((c) => {
        c.options.animation = false; c.resize(); c.update('none'); }); return true; })()`);
    await sleep(200);
    await shot(name, {full: false});
    await viewport(width, height, false);
}

async function shot(name, {full = true, script} = {}) {
    if (script) {
        await evaluate(script);
        await sleep(700);
    }
    // Les images en loading="lazy" hors écran ne se chargent pas d'elles-mêmes : on force leur chargement.
    await evaluate(`Promise.all([...document.images].map((img) => {
        img.loading = 'eager';
        return img.complete ? null : new Promise((r) => { img.onload = img.onerror = r; setTimeout(r, 4000); });
    })).then(() => true)`);
    let clip;
    if (full) {
        const height = await evaluate('Math.min(document.documentElement.scrollHeight, 6000)');
        const width = await evaluate('document.documentElement.clientWidth');
        clip = {x: 0, y: 0, width, height, scale: 1};
    }
    const {data} = await send('Page.captureScreenshot', {format: 'jpeg', quality: 82, captureBeyondViewport: full, clip});
    writeFileSync(join(OUT, name + '.jpg'), Buffer.from(data, 'base64'));
    console.log('capture', name);
}

// ---------------------------------------------------------------- Pages publiques (bureau)
await viewport(1366, 900, false);
const day = new Date(Date.now() + 6 * 864e5).toISOString().slice(0, 10);
const pages = [
    ['01-accueil', '/'],
    ['02-menu', '/menu'],
    ['03-menu-filtre', '/menu?categorie=2&tri=prix-asc'],
    ['04-fiche-plat', '/menu/7'],
    ['06-reservation', `/reservation?date=${day}&time=20:00&personnes=4`],
    ['07-suivi-reservation', '/reservation/suivi'],
    ['08-livraison', '/livraison'],
    ['09-a-propos', '/a-propos'],
    ['10-contact', '/contact'],
    ['11-page-introuvable', '/menu/99999'],
];
for (const [name, path] of pages) {
    await open(path);
    await shot(name);
}

// Panier rempli (ajout AJAX depuis la carte)
await open('/menu');
await evaluate(`(async () => { const forms = [...document.querySelectorAll('form[data-cart-form]')];
    for (const i of [0, 4, 9]) { forms[i].requestSubmit(); await new Promise(r => setTimeout(r, 500)); } return true; })()`);
await sleep(300);
await shot('05a-ajout-panier-toast', {full: false});
await open('/panier');
await shot('05b-panier');

// ---------------------------------------------------------------- Client connecté
await open('/commande');
await evaluate(`(() => { const f = document.querySelector('form[action$="/connexion"]');
    f.username.value = 'client'; f.password.value = 'client123'; f.submit(); return true; })()`);
await sleep(1500);
await shot('12-validation-commande');
await shot('12b-validation-sur-place', {
    script: `document.querySelector('[data-order-type][value="SUR_PLACE"]').click(); window.scrollTo(0, 0); true`,
});
await open('/compte');
await shot('13-mon-compte');
await open('/compte/commandes');
await shot('14-mes-commandes');
const firstOrder = await evaluate(`document.querySelector('tbody a')?.getAttribute('href')`);
if (firstOrder) {
    await open(firstOrder);
    await shot('15-suivi-commande');
}
await open('/compte/reservations');
await shot('16-mes-reservations');

// ---------------------------------------------------------------- Mobile
await viewport(390, 844, true);
for (const [name, path] of [['m1-accueil', '/'], ['m2-menu', '/menu'], ['m3-panier', '/panier'], ['m4-reservation', '/reservation']]) {
    await open(path);
    await shot(name, {full: false});
}
await open('/');
await shot('m5-menu-ouvert', {full: false, script: `document.querySelector('.navbar-toggler').click(); true`});

// Panier vidé pour ne pas laisser de trace dans la session de démonstration
await open('/panier');
await evaluate(`(() => { const f = document.querySelector('form[action$="/panier/vider"]'); if (f) HTMLFormElement.prototype.submit.call(f); return true; })()`);
await sleep(800);

// ---------------------------------------------------------------- Espace de gestion (administrateur)
await send('Network.clearBrowserCookies');
await viewport(1440, 900, false);
await open('/connexion');
await evaluate(`(() => { const f = document.querySelector('form[action$="/connexion"]');
    f.username.value = 'admin'; f.password.value = 'admin123'; f.submit(); return true; })()`);
await sleep(1500);
const adminPages = [
    ['a01-tableau-de-bord', '/admin'],
    ['a02-commandes-en-cours', '/admin/commandes'],
    ['a03-historique-commandes', '/admin/commandes/historique'],
    ['a05-saisie-commande', '/admin/commandes/nouvelle'],
    ['a06-reservations', '/admin/reservations'],
    ['a07-tables', '/admin/tables'],
    ['a08-livraisons', '/admin/livraisons'],
    ['a09-plats', '/admin/carte/plats'],
    ['a10-recette', '/admin/carte/plats/7/recette'],
    ['a11-categories', '/admin/carte/categories'],
    ['a12-stock', '/admin/stock'],
    ['a13-mouvements-stock', '/admin/stock/mouvements'],
    ['a14-livreurs', '/admin/livreurs'],
    ['a15-clients', '/admin/clients'],
    ['a17-messages', '/admin/messages?filtre=tous'],
    ['a18-statistiques', '/admin/statistiques'],
    ['a19-comptes', '/admin/utilisateurs'],
    ['a20-nouveau-compte', '/admin/utilisateurs/nouveau'],
];
for (const [name, path] of adminPages) {
    await open(path);
    await tallShot(name);
}
// Fiches : une commande en livraison et un client, pris dans les listes
await open('/admin/commandes/historique?type=LIVRAISON');
const deliveryOrder = await evaluate(`[...document.querySelectorAll('a[href^="/admin/commandes/"]')]
    .map(a => a.getAttribute('href')).find(h => /\\/admin\\/commandes\\/\\d+$/.test(h))`);
if (deliveryOrder) {
    await open(deliveryOrder);
    await tallShot('a04-fiche-commande');
}
await open('/admin/clients');
const customer = await evaluate(`[...document.querySelectorAll('a[href^="/admin/clients/"]')]
    .map(a => a.getAttribute('href')).find(h => /\\/admin\\/clients\\/\\d+$/.test(h))`);
if (customer) {
    await open(customer);
    await tallShot('a16-fiche-client');
}
await viewport(390, 844, true);
await open('/admin');
await evaluate(`(() => { if (window.Chart) Object.values(Chart.instances).forEach((c) => {
    c.options.animation = false; c.update('none'); }); return true; })()`);
await shot('am1-tableau-de-bord', {full: false});
await shot('am2-menu-gestion', {full: false, script: `document.querySelector('.adm-menu-btn').click(); true`});

// ---------------------------------------------------------------- Espace livreur
await send('Network.clearBrowserCookies');
await viewport(1440, 900, false);
await open('/connexion');
await evaluate(`(() => { const f = document.querySelector('form[action$="/connexion"]');
    f.username.value = 'livreur'; f.password.value = 'livreur123'; f.submit(); return true; })()`);
await sleep(1500);
await open('/compte');
await shot('l1-espace-livreur');
await viewport(390, 844, true);
await open('/compte');
await shot('lm1-espace-livreur', {full: false});

console.log(errors.length ? 'ERREURS JS :\n' + [...new Set(errors)].join('\n') : 'Aucune erreur JavaScript.');
ws.close();
browser.kill();
