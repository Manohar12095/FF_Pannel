#!/usr/bin/env node
/**
 * End-to-end smoke test against a running backend (docs/BUILD_PLAN.md phase 5).
 *
 *   1. create an admin first:  npm run admin:create
 *   2. start the server:       npm run dev   (or npm start)
 *   3. run:                    ADMIN_USER=you ADMIN_PASS=... node scripts/smoke.mjs http://localhost:4000
 *
 * Flow: health -> admin login -> create key -> activate -> validate -> disable -> validate fails.
 * Exits 0 only if every step behaves as documented in docs/BACKEND_API.md.
 */
import { randomUUID } from 'node:crypto';

const base = (process.argv[2] ?? process.env.BASE_URL ?? 'http://localhost:4000').replace(/\/+$/, '');
const user = process.env.ADMIN_USER;
const pass = process.env.ADMIN_PASS;

if (!user || !pass) {
  console.error('Set ADMIN_USER and ADMIN_PASS (create the account with `npm run admin:create`).');
  process.exit(1);
}

let cookie = '';
let failures = 0;

function ok(label, detail = '') {
  console.log(`PASS  ${label}${detail ? ` — ${detail}` : ''}`);
}

function fail(label, detail) {
  failures += 1;
  console.error(`FAIL  ${label} — ${detail}`);
}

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

function expect(label, actual, expected, body) {
  if (actual === expected) {
    ok(label, `HTTP ${actual}`);
    return true;
  }
  fail(label, `expected HTTP ${expected}, got HTTP ${actual}: ${JSON.stringify(body)?.slice(0, 200)}`);
  return false;
}

async function main() {
  const health = await call('GET', '/api/v1/health');
  expect('health', health.status, 200, health.body);

  const login = await call('POST', '/api/v1/admin/login', { username: user, password: pass });
  if (!expect('admin login', login.status, 200, login.body)) {
    console.error('Login failed; check ADMIN_USER / ADMIN_PASS.');
    return;
  }

  const created = await call('POST', '/api/v1/admin/keys', { count: 1, maxDevices: 2, note: 'smoke test' });
  if (!expect('create key', created.status, 201, created.body)) return;
  const entry = created.body?.keys?.[0];
  if (!entry?.key || !entry?.id) {
    fail('create key', 'response did not contain keys[0].key / keys[0].id');
    return;
  }
  ok('key format', entry.key);

  const deviceId = randomUUID();
  const license = { key: entry.key, deviceId, deviceLabel: 'smoke', appVersionCode: 1 };

  const activate = await call('POST', '/api/v1/license/activate', license);
  if (!expect('activate', activate.status, 200, activate.body)) return;
  if (activate.body?.status !== 'ACTIVE') fail('activate status', `expected ACTIVE, got ${activate.body?.status}`);
  else ok('activate status', 'ACTIVE');
  if (typeof activate.body?.receipt !== 'string' || !activate.body.receipt.includes('.')) {
    fail('receipt', 'missing signed receipt');
  } else {
    ok('receipt', 'signed payload returned');
  }

  const validate = await call('POST', '/api/v1/license/validate', license);
  if (expect('validate', validate.status, 200, validate.body)) ok('validate status', String(validate.body?.status));

  const disable = await call('PATCH', `/api/v1/admin/keys/${entry.id}`, { enabled: false });
  expect('disable key', disable.status, 200, disable.body);

  const blocked = await call('POST', '/api/v1/license/validate', license);
  if (expect('validate after disable', blocked.status, 403, blocked.body)) {
    const code = blocked.body?.error?.code;
    if (code === 'KEY_DISABLED') ok('error code', code);
    else fail('error code', `expected KEY_DISABLED, got ${code}`);
  }

  const stats = await call('GET', '/api/v1/admin/stats');
  expect('admin stats', stats.status, 200, stats.body);

  const audit = await call('GET', '/api/v1/admin/audit');
  if (expect('audit log', audit.status, 200, audit.body)) {
    const actions = (audit.body?.entries ?? []).map((e) => e.action);
    for (const wanted of ['key.create', 'key.update']) {
      if (actions.includes(wanted)) ok(`audit ${wanted}`);
      else fail(`audit ${wanted}`, `actions seen: ${actions.join(', ') || 'none'}`);
    }
  }
}

try {
  await main();
} catch (error) {
  fail('smoke', error instanceof Error ? error.message : String(error));
}

if (failures > 0) {
  console.error(`\n${failures} step(s) failed.`);
  process.exit(1);
}
console.log('\nAll smoke steps passed.');
