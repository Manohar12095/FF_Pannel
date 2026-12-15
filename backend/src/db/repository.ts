import type { DatabaseSync } from 'node:sqlite';
import type {
  AdminRow,
  AuditRow,
  BindingRow,
  KeyListFilter,
  KeyListResult,
  KeyRow,
  NewKeyRow,
  StatusCounts,
  UserRow,
} from './types.js';

/**
 * All persistence goes through this interface. Swapping SQLite for Postgres later means
 * implementing this interface only (docs/ARCHITECTURE.md section 5).
 */
export interface Repository {
  transaction<T>(fn: () => T): T;

  findKeyByHash(hash: string): KeyRow | null;
  findKeyById(id: number): KeyRow | null;
  insertKey(row: NewKeyRow): number;
  updateKey(
    id: number,
    patch: {
      enabled?: number;
      expires_at?: number | null;
      duration_days?: number | null;
      max_devices?: number;
      user_id?: number | null;
      note?: string | null;
      first_activated_at?: number | null;
    },
    now: number,
  ): void;
  listKeys(filter: KeyListFilter, now: number): KeyListResult;
  statusCounts(now: number): StatusCounts;
  activationsSince(since: number): number;

  findBinding(keyId: number, deviceHash: string): BindingRow | null;
  listBindings(keyId: number): BindingRow[];
  countBindings(keyId: number): number;
  insertBinding(keyId: number, deviceHash: string, label: string | null, now: number): number;
  deleteBinding(keyId: number, bindingId: number): boolean;
  deleteBindingsForKey(keyId: number): number;
  touchBinding(id: number, now: number): void;

  findUser(id: number): UserRow | null;
  listUsers(q?: string | undefined): UserRow[];
  insertUser(displayName: string, contact: string | null, notes: string | null, now: number): number;
  updateUser(
    id: number,
    patch: { display_name?: string; contact?: string | null; notes?: string | null },
  ): void;

  insertAudit(entry: {
    adminId: number | null;
    action: string;
    targetType: string | null;
    targetId: number | null;
    detail: unknown;
    ip: string | null;
    now: number;
  }): void;
  listAudit(page: number, pageSize: number): { rows: AuditRow[]; total: number };

  findAdminByUsername(username: string): AdminRow | null;
  findAdminById(id: number): AdminRow | null;
  insertAdmin(username: string, passwordHash: string, now: number): number;
  recordLoginFailure(id: number, failedLogins: number, lockedUntil: number | null): void;
  recordLoginSuccess(id: number, now: number): void;
  countAdmins(): number;
}

/** Derived status expression used for filtering and counting (never stored). */
const STATUS_SQL = `CASE
  WHEN enabled = 0 THEN 'DISABLED'
  WHEN expires_at IS NOT NULL AND expires_at <= ? THEN 'EXPIRED'
  WHEN first_activated_at IS NULL THEN 'UNUSED'
  ELSE 'ACTIVE'
END`;

export class SqliteRepository implements Repository {
  private readonly db: DatabaseSync;
  private inTransaction = false;

  constructor(db: DatabaseSync) {
    this.db = db;
  }

  transaction<T>(fn: () => T): T {
    if (this.inTransaction) return fn();
    this.db.exec('BEGIN IMMEDIATE');
    this.inTransaction = true;
    try {
      const result = fn();
      this.db.exec('COMMIT');
      return result;
    } catch (error) {
      try {
        this.db.exec('ROLLBACK');
      } catch {
        // keep the original error
      }
      throw error;
    } finally {
      this.inTransaction = false;
    }
  }

  // ------------------------------------------------------------------ keys

  findKeyByHash(hash: string): KeyRow | null {
    const row = this.db.prepare('SELECT * FROM license_keys WHERE key_hash = ?').get(hash);
    return (row as KeyRow | undefined) ?? null;
  }

  findKeyById(id: number): KeyRow | null {
    const row = this.db.prepare('SELECT * FROM license_keys WHERE id = ?').get(id);
    return (row as KeyRow | undefined) ?? null;
  }

  insertKey(row: NewKeyRow): number {
    const result = this.db
      .prepare(
        `INSERT INTO license_keys
          (key_hash, key_prefix, user_id, enabled, max_devices, duration_days, expires_at,
           first_activated_at, note, created_by, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      )
      .run(
        row.key_hash,
        row.key_prefix,
        row.user_id,
        row.enabled,
        row.max_devices,
        row.duration_days,
        row.expires_at,
        row.first_activated_at ?? null,
        row.note,
        row.created_by,
        row.created_at,
        row.updated_at,
      );
    return Number(result.lastInsertRowid);
  }

  updateKey(
    id: number,
    patch: {
      enabled?: number;
      expires_at?: number | null;
      duration_days?: number | null;
      max_devices?: number;
      user_id?: number | null;
      note?: string | null;
      first_activated_at?: number | null;
    },
    now: number,
  ): void {
    const sets: string[] = [];
    const args: Array<string | number | null> = [];
    const assign = (column: string, value: string | number | null | undefined): void => {
      if (value === undefined) return;
      sets.push(`${column} = ?`);
      args.push(value);
    };
    assign('enabled', patch.enabled);
    assign('expires_at', patch.expires_at);
    assign('duration_days', patch.duration_days);
    assign('max_devices', patch.max_devices);
    assign('user_id', patch.user_id);
    assign('note', patch.note);
    assign('first_activated_at', patch.first_activated_at);
    if (sets.length === 0) return;
    sets.push('updated_at = ?');
    args.push(now);
    args.push(id);
    this.db.prepare(`UPDATE license_keys SET ${sets.join(', ')} WHERE id = ?`).run(...args);
  }

  listKeys(filter: KeyListFilter, now: number): KeyListResult {
    const where: string[] = [];
    const args: Array<string | number> = [];
    if (filter.status) {
      where.push(`${STATUS_SQL} = ?`);
      args.push(now, filter.status);
    }
    if (filter.userId !== undefined) {
      where.push('user_id = ?');
      args.push(filter.userId);
    }
    if (filter.q) {
      where.push('(key_prefix LIKE ? OR note LIKE ?)');
      args.push(`%${filter.q}%`, `%${filter.q}%`);
    }
    const whereSql = where.length > 0 ? `WHERE ${where.join(' AND ')}` : '';

    const totalRow = this.db
      .prepare(`SELECT COUNT(*) AS n FROM license_keys ${whereSql}`)
      .get(...args) as { n: number } | undefined;

    const page = Math.max(1, filter.page ?? 1);
    const pageSize = Math.min(100, Math.max(1, filter.pageSize ?? 25));
    const rows = this.db
      .prepare(`SELECT * FROM license_keys ${whereSql} ORDER BY id DESC LIMIT ? OFFSET ?`)
      .all(...args, pageSize, (page - 1) * pageSize) as unknown as KeyRow[];

    return { rows, total: totalRow?.n ?? 0 };
  }

  statusCounts(now: number): StatusCounts {
    const row = this.db
      .prepare(
        `SELECT
           SUM(CASE WHEN enabled = 1 AND (expires_at IS NULL OR expires_at > ?) AND first_activated_at IS NOT NULL THEN 1 ELSE 0 END) AS active,
           SUM(CASE WHEN enabled = 1 AND (expires_at IS NULL OR expires_at > ?) AND first_activated_at IS NULL THEN 1 ELSE 0 END) AS unused,
           SUM(CASE WHEN enabled = 1 AND expires_at IS NOT NULL AND expires_at <= ? THEN 1 ELSE 0 END) AS expired,
           SUM(CASE WHEN enabled = 0 THEN 1 ELSE 0 END) AS disabled
         FROM license_keys`,
      )
      .get(now, now, now) as { active: number | null; unused: number | null; expired: number | null; disabled: number | null };
    return {
      active: row.active ?? 0,
      unused: row.unused ?? 0,
      expired: row.expired ?? 0,
      disabled: row.disabled ?? 0,
    };
  }

  activationsSince(since: number): number {
    const row = this.db
      .prepare('SELECT COUNT(*) AS n FROM license_keys WHERE first_activated_at IS NOT NULL AND first_activated_at >= ?')
      .get(since) as { n: number } | undefined;
    return row?.n ?? 0;
  }

  // --------------------------------------------------------------- bindings

  findBinding(keyId: number, deviceHash: string): BindingRow | null {
    const row = this.db
      .prepare('SELECT * FROM device_bindings WHERE key_id = ? AND device_hash = ?')
      .get(keyId, deviceHash);
    return (row as BindingRow | undefined) ?? null;
  }

  listBindings(keyId: number): BindingRow[] {
    return this.db
      .prepare('SELECT * FROM device_bindings WHERE key_id = ? ORDER BY id ASC')
      .all(keyId) as unknown as BindingRow[];
  }

  countBindings(keyId: number): number {
    const row = this.db
      .prepare('SELECT COUNT(*) AS n FROM device_bindings WHERE key_id = ?')
      .get(keyId) as { n: number } | undefined;
    return row?.n ?? 0;
  }

  insertBinding(keyId: number, deviceHash: string, label: string | null, now: number): number {
    const result = this.db
      .prepare(
        `INSERT INTO device_bindings (key_id, device_hash, device_label, first_seen_at, last_seen_at)
         VALUES (?, ?, ?, ?, ?)`,
      )
      .run(keyId, deviceHash, label, now, now);
    return Number(result.lastInsertRowid);
  }

  deleteBinding(keyId: number, bindingId: number): boolean {
    const result = this.db
      .prepare('DELETE FROM device_bindings WHERE id = ? AND key_id = ?')
      .run(bindingId, keyId);
    return result.changes > 0;
  }

  deleteBindingsForKey(keyId: number): number {
    const result = this.db.prepare('DELETE FROM device_bindings WHERE key_id = ?').run(keyId);
    return Number(result.changes);
  }

  touchBinding(id: number, now: number): void {
    this.db.prepare('UPDATE device_bindings SET last_seen_at = ? WHERE id = ?').run(now, id);
  }

  // ------------------------------------------------------------------ users

  findUser(id: number): UserRow | null {
    const row = this.db.prepare('SELECT * FROM users WHERE id = ?').get(id);
    return (row as UserRow | undefined) ?? null;
  }

  listUsers(q?: string | undefined): UserRow[] {
    if (q) {
      return this.db
        .prepare('SELECT * FROM users WHERE display_name LIKE ? OR contact LIKE ? ORDER BY id DESC LIMIT 200')
        .all(`%${q}%`, `%${q}%`) as unknown as UserRow[];
    }
    return this.db.prepare('SELECT * FROM users ORDER BY id DESC LIMIT 200').all() as unknown as UserRow[];
  }

  insertUser(displayName: string, contact: string | null, notes: string | null, now: number): number {
    const result = this.db
      .prepare('INSERT INTO users (display_name, contact, notes, created_at) VALUES (?, ?, ?, ?)')
      .run(displayName, contact, notes, now);
    return Number(result.lastInsertRowid);
  }

  updateUser(
    id: number,
    patch: { display_name?: string; contact?: string | null; notes?: string | null },
  ): void {
    const sets: string[] = [];
    const args: Array<string | number | null> = [];
    if (patch.display_name !== undefined) {
      sets.push('display_name = ?');
      args.push(patch.display_name);
    }
    if (patch.contact !== undefined) {
      sets.push('contact = ?');
      args.push(patch.contact);
    }
    if (patch.notes !== undefined) {
      sets.push('notes = ?');
      args.push(patch.notes);
    }
    if (sets.length === 0) return;
    args.push(id);
    this.db.prepare(`UPDATE users SET ${sets.join(', ')} WHERE id = ?`).run(...args);
  }

  // ------------------------------------------------------------------ audit

  insertAudit(entry: {
    adminId: number | null;
    action: string;
    targetType: string | null;
    targetId: number | null;
    detail: unknown;
    ip: string | null;
    now: number;
  }): void {
    this.db
      .prepare(
        `INSERT INTO audit_log (admin_id, action, target_type, target_id, detail, ip, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      )
      .run(
        entry.adminId,
        entry.action,
        entry.targetType,
        entry.targetId,
        entry.detail === undefined || entry.detail === null ? null : JSON.stringify(entry.detail),
        entry.ip,
        entry.now,
      );
  }

  listAudit(page: number, pageSize: number): { rows: AuditRow[]; total: number } {
    const totalRow = this.db.prepare('SELECT COUNT(*) AS n FROM audit_log').get() as { n: number } | undefined;
    const rows = this.db
      .prepare('SELECT * FROM audit_log ORDER BY id DESC LIMIT ? OFFSET ?')
      .all(pageSize, Math.max(0, (page - 1) * pageSize)) as unknown as AuditRow[];
    return { rows, total: totalRow?.n ?? 0 };
  }

  // ----------------------------------------------------------------- admins

  findAdminByUsername(username: string): AdminRow | null {
    const row = this.db.prepare('SELECT * FROM admins WHERE username = ? COLLATE NOCASE').get(username);
    return (row as AdminRow | undefined) ?? null;
  }

  findAdminById(id: number): AdminRow | null {
    const row = this.db.prepare('SELECT * FROM admins WHERE id = ?').get(id);
    return (row as AdminRow | undefined) ?? null;
  }

  insertAdmin(username: string, passwordHash: string, now: number): number {
    const result = this.db
      .prepare('INSERT INTO admins (username, password_hash, created_at) VALUES (?, ?, ?)')
      .run(username, passwordHash, now);
    return Number(result.lastInsertRowid);
  }

  recordLoginFailure(id: number, failedLogins: number, lockedUntil: number | null): void {
    this.db
      .prepare('UPDATE admins SET failed_logins = ?, locked_until = ? WHERE id = ?')
      .run(failedLogins, lockedUntil, id);
  }

  recordLoginSuccess(id: number, now: number): void {
    this.db
      .prepare('UPDATE admins SET failed_logins = 0, locked_until = NULL, last_login_at = ? WHERE id = ?')
      .run(now, id);
  }

  countAdmins(): number {
    const row = this.db.prepare('SELECT COUNT(*) AS n FROM admins').get() as { n: number } | undefined;
    return row?.n ?? 0;
  }
}
