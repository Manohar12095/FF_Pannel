#!/usr/bin/env node
/**
 * Dev helper: prove a licence key works against the running backend, then clear the test device binding.
 *
 *   ADMIN_USER=you ADMIN_PASS=... node scripts/verifyKey.mjs <key> [baseUrl]
 *
 * Steps: health -> activate (random test device) -> validate -> admin reset device bindings.
 * Exits 0 only when the key activates and validates. Leaves the key unused for the real phone.
 */
import { randomUUID } from 'node:crypto';

const key = process.argv[2];
const base = (process.argv[3] ?? process.env.BASE_URL ?? 'http://127.0.0.1:8787').replace(/\/+$/, '');
const user = process.env.ADMIN_USER;
const pass = process.env.ADMIN_PASS;

if (!key) {
  console.error('Usage: node scripts/verifyKey.mjs <key> [baseUrl]');
  process.exit(1);
}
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

let failures = 0;
function check(label, condition, detail = '') {
  if (condition) {
    console.log(`PASS  ${label}${detail ? ` — ${detail}` : ''}`);
  } else {
    failures += 1;
    console.error(`FAIL  ${label}${detail ? ` — ${detail}` : ''}`);
  }
}

const health = await call('GET', '/api/v1/health');
check('health', health.status === 200, `HTTP ${health.status}`);

const license = { key, deviceId: randomUUID(), deviceLabel: 'verify-script', appVersionCode: 1 };

const activate = await call('POST', '/api/v1/license/activate', license);
check('activate', activate.status === 200, `HTTP ${activate.status} ${activate.text.slice(0, 160)}`);
check('activate status', activate.body?.status === 'ACTIVE', String(activate.body?.status));
check('receipt', typeof activate.body?.receipt === 'string' && activate.body.receipt.includes('.'));

const validate = await call('POST', '/api/v1/license/validate', license);
check('validate', validate.status === 200, `HTTP ${validate.status}`);
check('validate status', validate.body?.status === 'ACTIVE', String(validate.body?.status));

const login = await call('POST', '/api/v1/admin/login', { username: user, password: pass });
check('admin login', login.status === 200, `HTTP ${login.status}`);

if (login.status === 200) {
  const list = await call('GET', '/api/v1/admin/keys?q=' + encodeURIComponent(key.slice(0, 9)));
  const found = (list.body?.keys ?? []).find((k) => k.keyPrefix === key.slice(0, 9));
  const id = found?.id ?? activate.body?.keyId;
  if (id) {
    const reset = await call('POST', `/api/v1/admin/keys/${id}/devices/reset`, {});
    check('clear test binding', reset.status === 200, `HTTP ${reset.status}`);
  } else {
    console.log('SKIP  clear test binding — key id not resolved');
  }
}

if (failures > 0) {
  console.error(`\n${failures} check(s) failed.`);
  process.exit(1);
}
console.log('\nKey is valid and ready for the phone.');
