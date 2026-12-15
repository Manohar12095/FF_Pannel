#!/usr/bin/env node
/**
 * Dev helper: log in to the admin API and mint a licence key, printing it once.
 *
 *   ADMIN_USER=you ADMIN_PASS=... node scripts/createKey.mjs [baseUrl] [days] [maxDevices] [note]
 *
 * The plaintext key is shown only here; the server stores just its hash.
 */
const base = (process.argv[2] ?? process.env.BASE_URL ?? 'http://127.0.0.1:8787').replace(/\/+$/, '');
const days = process.argv[3] ? Number(process.argv[3]) : 30;
const maxDevices = process.argv[4] ? Number(process.argv[4]) : 2;
const note = process.argv[5] ?? 'phone';

const user = process.env.ADMIN_USER;
const pass = process.env.ADMIN_PASS;
if (!user || !pass) {
  console.error('Set ADMIN_USER and ADMIN_PASS.');
  process.exit(1);
}

let cookie = '';
async function call(method, path, body) {
  const headers = { 'x-requested-with': 'drip-admin' };
  if (body !== undefined) headers['content-type'] = 'application/json';
  if (cookie) headers.cookie = cookie;
  const res = await fetch(`${base}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const setCookie = res.headers.get('set-cookie');
  if (setCookie) cookie = setCookie.split(';')[0];
  const text = await res.text();
  let json;
  try {
    json = text ? JSON.parse(text) : undefined;
  } catch {
    json = undefined;
  }
  return { status: res.status, body: json, text };
}

const login = await call('POST', '/api/v1/admin/login', { username: user, password: pass });
if (login.status !== 200) {
  console.error(`login failed: HTTP ${login.status} ${login.text.slice(0, 200)}`);
  process.exit(1);
}

const created = await call('POST', '/api/v1/admin/keys', {
  count: 1,
  maxDevices,
  durationDays: Number.isFinite(days) && days > 0 ? days : null,
  note,
});
if (created.status !== 201) {
  console.error(`create key failed: HTTP ${created.status} ${created.text.slice(0, 200)}`);
  process.exit(1);
}

const entry = created.body?.keys?.[0];
if (!entry?.key) {
  console.error('create key failed: response had no keys[0].key');
  process.exit(1);
}

console.log(`id=${entry.id}`);
console.log(`key=${entry.key}`);
console.log(`days=${days} maxDevices=${maxDevices} note=${note}`);
