/**
 * Nightly backup with SQLite "VACUUM INTO" (docs/BACKEND_API.md section 6).
 * Usage: npm run db:backup [targetDirectory]
 */
import { mkdirSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { loadDotEnvIfPresent } from '../config.js';
import { openDatabase } from '../db/database.js';

loadDotEnvIfPresent();

const dbPath = resolve(process.env.DATABASE_PATH?.trim() || './data/drip.db');
const targetDir = resolve(process.argv[2] ?? './backups');
mkdirSync(targetDir, { recursive: true });

const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const target = join(targetDir, `drip-${stamp}.db`);

const db = openDatabase(dbPath);
try {
  db.prepare('VACUUM INTO ?').run(target);
  console.log(`Backup written to ${target}`);
} catch (error) {
  console.error(`Backup failed: ${error instanceof Error ? error.message : 'unknown error'}`);
  process.exitCode = 1;
} finally {
  db.close();
}
