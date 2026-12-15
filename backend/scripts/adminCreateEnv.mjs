#!/usr/bin/env node
/**
 * Non-interactive admin creation for CI / smoke tests.
 * Usage: ADMIN_USERNAME=... ADMIN_PASSWORD=... node scripts/adminCreateEnv.mjs
 * The interactive `npm run admin:create` stays the normal path for humans.
 */
import { resolve } from 'node:path';
import { loadDotEnvIfPresent } from '../dist/config.js';
import { systemClock } from '../dist/clock.js';
import { openDatabase } from '../dist/db/database.js';
import { SqliteRepository } from '../dist/db/repository.js';
import { hashPassword } from '../dist/domain/password.js';

loadDotEnvIfPresent();

const username = (process.env.ADMIN_USERNAME ?? '').trim();
const password = process.env.ADMIN_PASSWORD ?? '';

if (username.length < 3 || username.length > 64) {
  console.error('ADMIN_USERNAME must be 3-64 characters.');
  process.exit(1);
}
if (password.length < 12) {
  console.error('ADMIN_PASSWORD must be at least 12 characters.');
  process.exit(1);
}

const dbPath = resolve(process.env.DATABASE_PATH?.trim() || './data/drip.db');
const db = openDatabase(dbPath);
try {
  const repo = new SqliteRepository(db);
  if (repo.findAdminByUsername(username)) {
    console.log(`Admin "${username}" already exists; nothing to do.`);
  } else {
    const id = repo.insertAdmin(username, await hashPassword(password), systemClock.now());
    console.log(`Created admin #${id} (${username}).`);
  }
} finally {
  db.close();
}
