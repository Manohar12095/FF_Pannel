import { chmodSync, existsSync, mkdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import type { DatabaseSync as DatabaseSyncType } from 'node:sqlite';

// `node:sqlite` is a prefix-only builtin that Vite 5's resolver does not recognise, so it is loaded through
// createRequire instead of a static import. Typechecking still uses the @types/node declaration.
const require = createRequire(import.meta.url);
const { DatabaseSync } = require('node:sqlite') as typeof import('node:sqlite');
type DatabaseSync = DatabaseSyncType;

export const SCHEMA_VERSION = 1;

/**
 * Locates schema.sql for both `tsx src/...` (dev) and `node dist/...` (built).
 * The build copies the file next to the compiled module; dev falls back to src/.
 */
function resolveSchemaPath(): string {
  const here = dirname(fileURLToPath(import.meta.url));
  const candidates = [join(here, 'schema.sql'), join(here, '..', '..', 'src', 'db', 'schema.sql')];
  for (const candidate of candidates) {
    if (existsSync(candidate)) return candidate;
  }
  throw new Error(`schema.sql not found (looked in ${candidates.join(', ')})`);
}

function currentVersion(db: DatabaseSync): number {
  try {
    const row = db.prepare('SELECT version FROM schema_meta LIMIT 1').get() as { version?: number } | undefined;
    return row?.version ?? 0;
  } catch {
    return 0;
  }
}

/** Applies migrations inside a single transaction. Safe to call on every start. */
export function migrate(db: DatabaseSync): void {
  if (currentVersion(db) >= SCHEMA_VERSION) return;
  const sql = readFileSync(resolveSchemaPath(), 'utf8');
  db.exec('BEGIN IMMEDIATE');
  try {
    db.exec(sql);
    db.exec(`UPDATE schema_meta SET version = ${SCHEMA_VERSION}`);
    db.exec('COMMIT');
  } catch (error) {
    try {
      db.exec('ROLLBACK');
    } catch {
      // ignore rollback failure, the original error matters
    }
    throw error;
  }
}

/** Opens (and creates when needed) the SQLite database with the required PRAGMAs. */
export function openDatabase(path: string): DatabaseSync {
  if (path !== ':memory:') {
    mkdirSync(dirname(path), { recursive: true });
  }
  const db = new DatabaseSync(path);
  db.exec('PRAGMA foreign_keys = ON');
  db.exec('PRAGMA busy_timeout = 5000');
  if (path !== ':memory:') {
    db.exec('PRAGMA journal_mode = WAL');
  }
  migrate(db);
  if (path !== ':memory:') {
    try {
      chmodSync(path, 0o600);
    } catch {
      // Windows and some volumes do not support chmod; the file lives outside the web root.
    }
  }
  return db;
}
