/**
 * Creates the first admin account. No default credentials, ever (docs/BACKEND_API.md section 5).
 * Usage: npm run admin:create
 */
import { createInterface } from 'node:readline/promises';
import { stdin, stdout } from 'node:process';
import { resolve } from 'node:path';
import { loadDotEnvIfPresent } from '../config.js';
import { systemClock } from '../clock.js';
import { openDatabase } from '../db/database.js';
import { SqliteRepository } from '../db/repository.js';
import { hashPassword } from '../domain/password.js';

loadDotEnvIfPresent();

const MIN_PASSWORD = 12;

async function main(): Promise<void> {
  const dbPath = resolve(process.env.DATABASE_PATH?.trim() || './data/drip.db');
  const db = openDatabase(dbPath);
  const repo = new SqliteRepository(db);
  const rl = createInterface({ input: stdin, output: stdout });

  try {
    const username = (await rl.question('Admin username: ')).trim();
    if (username.length < 3 || username.length > 64) {
      console.error('Username must be 3-64 characters.');
      process.exitCode = 1;
      return;
    }
    if (repo.findAdminByUsername(username)) {
      console.error('That username already exists.');
      process.exitCode = 1;
      return;
    }
    const password = await rl.question('Admin password (min 12 chars, input is hidden by the terminal scroll): ');
    if (password.length < MIN_PASSWORD) {
      console.error(`Password must be at least ${MIN_PASSWORD} characters.`);
      process.exitCode = 1;
      return;
    }
    const confirm = await rl.question('Repeat password: ');
    if (confirm !== password) {
      console.error('Passwords do not match.');
      process.exitCode = 1;
      return;
    }
    const hash = await hashPassword(password);
    const id = repo.insertAdmin(username, hash, systemClock.now());
    console.log(`Created admin #${id} (${username}). Sign in at /admin.`);
  } finally {
    rl.close();
    db.close();
  }
}

void main();
