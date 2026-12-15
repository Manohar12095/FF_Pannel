import { Router, type Request, type Response } from 'express';
import { z } from 'zod';
import type { AppConfig } from '../config.js';
import type { Clock } from '../clock.js';
import { DAY } from '../clock.js';
import type { Repository } from '../db/repository.js';
import type { KeyRow } from '../db/types.js';
import { deriveStatus, generateKey, keyHash, keyPrefix } from '../domain/keys.js';
import { hashPassword, verifyPassword } from '../domain/password.js';
import { AppError } from '../errors.js';
import {
  ADMIN_COOKIE,
  ADMIN_COOKIE_PATH,
  ADMIN_SESSION_SECONDS,
  adminAuth,
  requireCsrf,
  signAdminToken,
  type AdminClaims,
} from '../middleware/auth.js';
import { limiter } from '../middleware/rateLimit.js';
import { asyncHandler, validateBody, validateQuery } from '../middleware/validation.js';

const MAX_LOCKOUT_FAILURES = 5;
const LOCKOUT_SECONDS = 15 * 60;

const loginBody = z
  .object({
    username: z.string().min(1).max(64),
    password: z.string().min(1).max(200),
  })
  .strict();

const userCreateBody = z
  .object({
    displayName: z.string().min(1).max(60),
    contact: z.string().max(120).nullish(),
    notes: z.string().max(500).nullish(),
  })
  .strict();

const userPatchBody = z
  .object({
    displayName: z.string().min(1).max(60).optional(),
    contact: z.string().max(120).nullish(),
    notes: z.string().max(500).nullish(),
  })
  .strict();

const keyCreateBody = z
  .object({
    count: z.number().int().min(1).max(100),
    userId: z.number().int().positive().nullish(),
    expiresAt: z.number().int().positive().nullish(),
    durationDays: z.number().int().min(1).max(3650).nullish(),
    maxDevices: z.number().int().min(1).max(5).default(1),
    note: z.string().max(200).nullish(),
  })
  .strict()
  .refine((value) => !(value.expiresAt != null && value.durationDays != null), {
    message: 'Provide either expiresAt or durationDays, not both.',
  });

const keyPatchBody = z
  .object({
    enabled: z.boolean().optional(),
    expiresAt: z.number().int().positive().nullish(),
    durationDays: z.number().int().min(1).max(3650).nullish(),
    maxDevices: z.number().int().min(1).max(5).optional(),
    userId: z.number().int().positive().nullish(),
    note: z.string().max(200).nullish(),
  })
  .strict();

const keysQuery = z
  .object({
    status: z.enum(['ACTIVE', 'UNUSED', 'EXPIRED', 'DISABLED']).optional(),
    q: z.string().max(100).optional(),
    userId: z.coerce.number().int().positive().optional(),
    page: z.coerce.number().int().min(1).optional(),
    pageSize: z.coerce.number().int().min(1).max(100).optional(),
  })
  .strict();

const usersQuery = z.object({ q: z.string().max(100).optional() }).strict();
const auditQuery = z.object({ page: z.coerce.number().int().min(1).optional() }).strict();
const idParam = z.object({ id: z.coerce.number().int().positive() }).strict();
const deviceParam = z
  .object({ id: z.coerce.number().int().positive(), bindingId: z.coerce.number().int().positive() })
  .strict();

export interface AdminRouteDeps {
  config: AppConfig;
  repo: Repository;
  clock: Clock;
}

export function adminRoutes(deps: AdminRouteDeps): Router {
  const router = Router();
  const { config, repo, clock } = deps;

  // Every mutating admin call must be JSON + carry the custom header (CSRF defence, also on login).
  router.use(requireCsrf);

  // A fixed dummy hash keeps "unknown username" as slow as "wrong password".
  let dummyHashPromise: Promise<string> | null = null;
  const dummyHash = (): Promise<string> => {
    dummyHashPromise ??= hashPassword('drip-client-dummy-password');
    return dummyHashPromise;
  };

  const audit = (
    req: Request,
    res: Response,
    action: string,
    targetType: string | null,
    targetId: number | null,
    detail: unknown,
  ): void => {
    const admin = res.locals.admin as AdminClaims | undefined;
    repo.insertAudit({
      adminId: admin?.adminId ?? null,
      action,
      targetType,
      targetId,
      detail,
      ip: req.ip ?? null,
      now: clock.now(),
    });
  };

  const keyDto = (row: KeyRow, now: number) => {
    const user = row.user_id !== null ? repo.findUser(row.user_id) : null;
    return {
      id: row.id,
      keyPrefix: row.key_prefix,
      status: deriveStatus(row, now),
      enabled: row.enabled === 1,
      maxDevices: row.max_devices,
      durationDays: row.duration_days,
      expiresAt: row.expires_at,
      firstActivatedAt: row.first_activated_at,
      createdAt: row.created_at,
      note: row.note,
      userId: row.user_id,
      userDisplayName: user?.display_name ?? null,
      devicesUsed: repo.countBindings(row.id),
    };
  };

  // ------------------------------------------------------------------ session

  router.post(
    '/login',
    limiter(config.adminLoginIpLimit),
    validateBody(loginBody),
    asyncHandler(async (req, res) => {
      const body = req.body as { username: string; password: string };
      const now = clock.now();
      const admin = repo.findAdminByUsername(body.username);

      if (!admin) {
        await verifyPassword(body.password, await dummyHash());
        throw new AppError('UNAUTHORIZED', 'Invalid username or password.');
      }
      if (admin.locked_until !== null && admin.locked_until > now) {
        throw new AppError('UNAUTHORIZED', 'Invalid username or password.');
      }

      const ok = await verifyPassword(body.password, admin.password_hash);
      if (!ok) {
        const failures = admin.failed_logins + 1;
        const lockedUntil = failures >= MAX_LOCKOUT_FAILURES ? now + LOCKOUT_SECONDS : null;
        repo.recordLoginFailure(admin.id, lockedUntil === null ? failures : MAX_LOCKOUT_FAILURES, lockedUntil);
        throw new AppError('UNAUTHORIZED', 'Invalid username or password.');
      }

      repo.recordLoginSuccess(admin.id, now);
      const token = await signAdminToken(config.adminJwtSecret, { adminId: admin.id, username: admin.username });
      res.cookie(ADMIN_COOKIE, token, {
        httpOnly: true,
        secure: config.cookieSecure,
        sameSite: 'strict',
        path: ADMIN_COOKIE_PATH,
        maxAge: ADMIN_SESSION_SECONDS * 1000,
      });
      res.json({ admin: { id: admin.id, username: admin.username } });
    }),
  );

  router.use(adminAuth(config.adminJwtSecret));

  router.post('/logout', (_req, res) => {
    res.clearCookie(ADMIN_COOKIE, { path: ADMIN_COOKIE_PATH });
    res.json({ ok: true });
  });

  router.get('/me', (_req, res) => {
    const admin = res.locals.admin as AdminClaims;
    res.json({ admin: { id: admin.adminId, username: admin.username } });
  });

  // -------------------------------------------------------------------- stats

  router.get('/stats', (_req, res) => {
    const now = clock.now();
    const counts = repo.statusCounts(now);
    const totals = repo.listKeys({ page: 1, pageSize: 1 }, now);
    res.json({
      keys: {
        active: counts.active,
        unused: counts.unused,
        expired: counts.expired,
        disabled: counts.disabled,
        total: totals.total,
      },
      activationsLast7Days: repo.activationsSince(now - 7 * DAY),
      users: repo.listUsers().length,
    });
  });

  // -------------------------------------------------------------------- users

  router.get(
    '/users',
    validateQuery(usersQuery),
    (req, res) => {
      const q = (req.query as { q?: string }).q;
      res.json({
        users: repo.listUsers(q).map((user) => ({
          id: user.id,
          displayName: user.display_name,
          contact: user.contact,
          notes: user.notes,
          createdAt: user.created_at,
        })),
      });
    },
  );

  router.post(
    '/users',
    validateBody(userCreateBody),
    (req, res) => {
      const body = req.body as { displayName: string; contact?: string | null; notes?: string | null };
      const now = clock.now();
      const id = repo.insertUser(body.displayName, body.contact ?? null, body.notes ?? null, now);
      audit(req, res, 'user.create', 'user', id, { displayName: body.displayName });
      res.status(201).json({ id });
    },
  );

  router.patch(
    '/users/:id',
    validateBody(userPatchBody),
    (req, res, next) => {
      try {
        const { id } = idParam.parse(req.params);
        const existing = repo.findUser(id);
        if (!existing) throw new AppError('NOT_FOUND');
        const body = req.body as { displayName?: string; contact?: string | null; notes?: string | null };
        repo.updateUser(id, {
          display_name: body.displayName,
          contact: body.contact,
          notes: body.notes,
        });
        audit(req, res, 'user.update', 'user', id, { fields: Object.keys(body) });
        res.json({ ok: true });
      } catch (error) {
        next(error);
      }
    },
  );

  // --------------------------------------------------------------------- keys

  router.get(
    '/keys',
    validateQuery(keysQuery),
    (req, res) => {
      const query = req.query as { status?: 'ACTIVE' | 'UNUSED' | 'EXPIRED' | 'DISABLED'; q?: string; userId?: number; page?: number; pageSize?: number };
      const now = clock.now();
      const result = repo.listKeys(
        { status: query.status, userId: query.userId, q: query.q, page: query.page ?? 1, pageSize: query.pageSize ?? 25 },
        now,
      );
      res.json({
        keys: result.rows.map((row) => keyDto(row, now)),
        total: result.total,
        page: query.page ?? 1,
        pageSize: query.pageSize ?? 25,
      });
    },
  );

  router.post(
    '/keys',
    validateBody(keyCreateBody),
    (req, res) => {
      const body = req.body as {
        count: number;
        userId?: number | null;
        expiresAt?: number | null;
        durationDays?: number | null;
        maxDevices: number;
        note?: string | null;
      };
      const now = clock.now();
      if (body.userId != null && !repo.findUser(body.userId)) throw new AppError('NOT_FOUND', 'User not found.');
      const admin = res.locals.admin as AdminClaims;

      const created: Array<{ id: number; key: string; keyPrefix: string }> = [];
      repo.transaction(() => {
        for (let i = 0; i < body.count; i += 1) {
          let plaintext = generateKey();
          let hash = keyHash(config.keyPepper, plaintext);
          // Collisions are astronomically unlikely; retry rather than fail the batch.
          for (let attempt = 0; attempt < 5 && repo.findKeyByHash(hash); attempt += 1) {
            plaintext = generateKey();
            hash = keyHash(config.keyPepper, plaintext);
          }
          if (repo.findKeyByHash(hash)) throw new AppError('INTERNAL', 'Key generation failed.');
          const id = repo.insertKey({
            key_hash: hash,
            key_prefix: keyPrefix(plaintext),
            user_id: body.userId ?? null,
            enabled: 1,
            max_devices: body.maxDevices,
            duration_days: body.durationDays ?? null,
            expires_at: body.expiresAt ?? null,
            note: body.note ?? null,
            created_by: admin.adminId,
            created_at: now,
            updated_at: now,
          });
          created.push({ id, key: plaintext, keyPrefix: keyPrefix(plaintext) });
        }
      });
      audit(req, res, 'key.create', 'key', created[0]?.id ?? null, {
        count: created.length,
        userId: body.userId ?? null,
        durationDays: body.durationDays ?? null,
        expiresAt: body.expiresAt ?? null,
        maxDevices: body.maxDevices,
      });
      res.status(201).json({ keys: created });
    },
  );

  router.get('/keys/:id', (req, res, next) => {
    try {
      const { id } = idParam.parse(req.params);
      const row = repo.findKeyById(id);
      if (!row) throw new AppError('NOT_FOUND');
      const now = clock.now();
      res.json({
        key: keyDto(row, now),
        devices: repo.listBindings(id).map((binding) => ({
          id: binding.id,
          deviceLabel: binding.device_label,
          firstSeenAt: binding.first_seen_at,
          lastSeenAt: binding.last_seen_at,
        })),
      });
    } catch (error) {
      next(error);
    }
  });

  router.patch('/keys/:id', validateBody(keyPatchBody), (req, res, next) => {
    try {
      const { id } = idParam.parse(req.params);
      const row = repo.findKeyById(id);
      if (!row) throw new AppError('NOT_FOUND');
      const body = req.body as {
        enabled?: boolean;
        expiresAt?: number | null;
        durationDays?: number | null;
        maxDevices?: number;
        userId?: number | null;
        note?: string | null;
      };
      const now = clock.now();
      if (body.userId != null && !repo.findUser(body.userId)) throw new AppError('NOT_FOUND', 'User not found.');

      const patch: Parameters<Repository['updateKey']>[1] = {};
      if (body.enabled !== undefined) patch.enabled = body.enabled ? 1 : 0;
      if (body.maxDevices !== undefined) patch.max_devices = body.maxDevices;
      if (body.userId !== undefined) patch.user_id = body.userId ?? null;
      if (body.note !== undefined) patch.note = body.note ?? null;
      if (body.expiresAt !== undefined) patch.expires_at = body.expiresAt ?? null;
      if (body.durationDays !== undefined) {
        patch.duration_days = body.durationDays ?? null;
        // Duration applies from now for an activated key; for a new key it is applied on first activation.
        patch.expires_at = body.durationDays == null ? null : row.first_activated_at === null ? null : now + body.durationDays * DAY;
      }

      repo.updateKey(id, patch, now);
      audit(req, res, 'key.update', 'key', id, {
        enabled: body.enabled ?? null,
        expiresAt: patch.expires_at ?? null,
        maxDevices: body.maxDevices ?? null,
        userId: body.userId ?? null,
      });
      const fresh = repo.findKeyById(id);
      res.json({ key: fresh ? keyDto(fresh, now) : null });
    } catch (error) {
      next(error);
    }
  });

  router.delete('/keys/:id/devices/:bindingId', (req, res, next) => {
    try {
      const { id, bindingId } = deviceParam.parse(req.params);
      const row = repo.findKeyById(id);
      if (!row) throw new AppError('NOT_FOUND');
      const removed = repo.deleteBinding(id, bindingId);
      if (!removed) throw new AppError('NOT_FOUND');
      audit(req, res, 'device.remove', 'key', id, { bindingId });
      res.json({ ok: true });
    } catch (error) {
      next(error);
    }
  });

  router.post(
    '/keys/:id/devices/reset',
    validateBody(z.object({}).strict()),
    (req, res, next) => {
      try {
        const { id } = idParam.parse(req.params);
        const row = repo.findKeyById(id);
        if (!row) throw new AppError('NOT_FOUND');
        const removed = repo.deleteBindingsForKey(id);
        audit(req, res, 'device.reset', 'key', id, { removed });
        res.json({ ok: true, removed });
      } catch (error) {
        next(error);
      }
    },
  );

  // -------------------------------------------------------------------- audit

  router.get('/audit', validateQuery(auditQuery), (req, res) => {
    const page = (req.query as { page?: number }).page ?? 1;
    const result = repo.listAudit(page, 50);
    res.json({
      entries: result.rows.map((entry) => ({
        id: entry.id,
        adminId: entry.admin_id,
        action: entry.action,
        targetType: entry.target_type,
        targetId: entry.target_id,
        detail: entry.detail,
        ip: entry.ip,
        createdAt: entry.created_at,
      })),
      total: result.total,
      page,
    });
  });

  return router;
}
