#!/usr/bin/env node
/**
 * Exécute la collection Postman sans installer Postman ni Newman : chaque requête est envoyée dans l'ordre
 * de la collection, avec ses scripts « Pre-request » et « Tests » (sous-ensemble de l'API pm utilisé par
 * la collection : pm.test, pm.expect, pm.response, pm.collectionVariables).
 *
 * Usage : node tools/postman-check.mjs [collection.json] [baseUrl]
 *   par défaut docs/postman/koul-wakel-api.postman_collection.json et http://localhost:8080
 * Code de sortie 1 si une assertion échoue.
 */
import { readFileSync } from 'node:fs';

const file = process.argv[2] ?? 'docs/postman/koul-wakel-api.postman_collection.json';
const collection = JSON.parse(readFileSync(file, 'utf8'));
const vars = new Map(collection.variable.map((v) => [v.key, v.value]));
if (process.argv[3]) vars.set('baseUrl', process.argv[3]);

let passed = 0;
const failures = [];

// ------------------------------------------------------------------ assertions (façon chai)
function expect(actual) {
    const state = { negate: false };
    const check = (ok, message) => {
        if (state.negate ? ok : !ok) {
            throw new Error((state.negate ? 'non attendu : ' : '') + message);
        }
    };
    const show = (v) => JSON.stringify(v);
    const chain = {
        get to() { return chain; },
        get be() { return chain; },
        get have() { return chain; },
        get at() { return chain; },
        get not() { state.negate = !state.negate; return chain; },
        get true() { check(actual === true, `${show(actual)} devrait valoir true`); return chain; },
        get false() { check(actual === false, `${show(actual)} devrait valoir false`); return chain; },
        get empty() { check(actual != null && Object.keys(actual).length === 0, `${show(actual)} devrait être vide`); return chain; },
        equal(expected) { check(actual === expected, `${show(actual)} devrait être égal à ${show(expected)}`); return chain; },
        eql(expected) { check(show(actual) === show(expected), `${show(actual)} devrait être égal à ${show(expected)}`); return chain; },
        above(n) { check(actual > n, `${show(actual)} devrait être > ${n}`); return chain; },
        most(n) { check(actual <= n, `${show(actual)} devrait être ≤ ${n}`); return chain; },
        least(n) { check(actual >= n, `${show(actual)} devrait être ≥ ${n}`); return chain; },
        closeTo(n, delta) { check(Math.abs(actual - n) <= delta, `${show(actual)} devrait valoir ${n} (± ${delta})`); return chain; },
        include(v) { check(actual != null && actual.includes(v), `${show(actual)} devrait contenir ${show(v)}`); return chain; },
        match(re) { check(re.test(actual), `${show(actual)} devrait respecter ${re}`); return chain; },
        oneOf(list) { check(list.includes(actual), `${show(actual)} devrait faire partie de ${show(list)}`); return chain; },
        property(name) { check(actual != null && Object.hasOwn(actual, name), `propriété « ${name} » attendue dans ${show(actual)}`); return chain; },
    };
    return chain;
}

// ------------------------------------------------------------------ bac à sable pm
function sandbox(item, response) {
    const store = {
        get: (k) => vars.get(k),
        set: (k, v) => vars.set(k, String(v)),
        has: (k) => vars.has(k),
    };
    const pm = {
        collectionVariables: store,
        variables: store,
        environment: store,
        expect,
        test(name, fn) {
            try {
                fn();
                passed++;
            } catch (e) {
                failures.push(`${item}  ›  ${name}\n      ${e.message}`);
            }
        },
    };
    if (response) {
        pm.response = {
            code: response.status,
            status: response.statusText,
            headers: { has: (h) => response.headers.has(h), get: (h) => response.headers.get(h) },
            text: () => response.body,
            json: () => JSON.parse(response.body),
            to: { have: { status(code) {
                if (response.status !== code) {
                    throw new Error(`statut ${response.status} au lieu de ${code} — ${response.body.slice(0, 300)}`);
                }
            } } },
        };
    }
    return pm;
}

function run(scripts, listen, item, response) {
    for (const event of scripts) {
        if (event?.listen === listen) {
            // Scripts de la collection elle-même (fichier versionné du projet), exécutés comme dans Postman
            new Function('pm', event.script.exec.join('\n'))(sandbox(item, response));
        }
    }
}

const resolve = (text) => text.replace(/\{\{(\$?\w+)\}\}/g, (all, name) => {
    if (name === '$timestamp') return String(Math.floor(Date.now() / 1000));
    if (name === '$randomInt') return String(Math.floor(Math.random() * 1000));
    return vars.has(name) ? vars.get(name) : all;
});

function authHeader(auth) {
    if (!auth || auth.type !== 'basic') return null;
    const field = (k) => resolve(auth.basic.find((b) => b.key === k)?.value ?? '');
    return 'Basic ' + Buffer.from(`${field('username')}:${field('password')}`).toString('base64');
}

// ------------------------------------------------------------------ exécution
async function walk(items, inheritedAuth, events, path) {
    for (const item of items) {
        const auth = item.request?.auth ?? item.auth ?? inheritedAuth;
        const scripts = [...events, ...(item.event ?? [])];
        if (item.item) {
            console.log(`\n${item.name}`);
            await walk(item.item, auth, scripts, [...path, item.name]);
            continue;
        }
        const name = `${path.at(-1)} › ${item.name}`;
        run(scripts, 'prerequest', name);
        const { method, url, header = [], body } = item.request;
        const headers = Object.fromEntries(header.map((h) => [h.key, resolve(h.value)]));
        const authorization = authHeader(auth);
        if (authorization) headers.Authorization = authorization;
        const started = performance.now();
        const res = await fetch(resolve(url.raw), {
            method, headers, body: body?.raw ? resolve(body.raw) : undefined, redirect: 'manual',
        });
        const response = { status: res.status, statusText: res.statusText, headers: res.headers, body: await res.text() };
        const before = failures.length;
        run(scripts, 'test', name, response);
        const ms = Math.round(performance.now() - started);
        const mark = failures.length > before ? '✗' : '✓';
        console.log(`  ${mark} ${method.padEnd(6)} ${resolve(url.raw).replace(vars.get('baseUrl'), '')}  → ${res.status} (${ms} ms)`);
    }
}

const requests = (items) => items.reduce((n, i) => n + (i.item ? requests(i.item) : 1), 0);
console.log(`${collection.info.name} — ${requests(collection.item)} requêtes sur ${vars.get('baseUrl')}`);
try {
    await walk(collection.item, collection.auth, collection.event ?? [], [collection.info.name]);
} catch (e) {
    console.error(`\nArrêt : ${e.message} (l'application est-elle lancée sur ${vars.get('baseUrl')} ?)`);
    process.exit(2);
}

console.log(`\n${passed} assertions réussies, ${failures.length} en échec.`);
if (failures.length) {
    console.log('\n' + failures.map((f) => '  ✗ ' + f).join('\n'));
    process.exit(1);
}
