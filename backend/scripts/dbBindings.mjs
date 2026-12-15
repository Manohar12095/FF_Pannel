#!/usr/bin/env node
/** Dev helper: show device bindings per licence key (read-only). */
import { DatabaseSync } from 'node:sqlite';

const path = process.env.DATABASE_PATH?.trim() || './data/drip.sqlite';
const db = new DatabaseSync(path, { readOnly: true });
const cols = db.prepare('pragma table_info(device_bindings)').all().map((c) => c.name);
console.log('device_bindings cols:', cols.join(', '));
const rows = db.prepare('select * from device_bindings').all();
console.log(`bindings: ${rows.length}`);
for (const r of rows) console.log(JSON.stringify(r));
const keys = db.prepare('select id, key_prefix, enabled, max_devices, duration_days, expires_at, first_activated_at, note from license_keys').all();
console.log(`\nkeys: ${keys.length}`);
for (const k of keys) console.log(JSON.stringify(k));
db.close();
