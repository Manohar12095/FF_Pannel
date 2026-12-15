import { generateKeyPairSync, randomUUID } from 'node:crypto';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import type { Express } from 'express';
import request from 'supertest';
import { createApp } from '../src/app.js';
import { mutableClock } from '../src/clock.js';
import type { AppConfig } from '../src/config.js';
import { openDatabase } from '../src/db/database.js';
import { SqliteRepository } from '../src/db/repository.js';
import { keyHash, keyPrefix, generateKey, normalizeKey } from '../src/domain/keys.js';
import { hashPassword } from '../src/domain/password.js';
import { FailedAttemptTracker } from '../src/middleware/rateLimit.js';

export const ADMIN_USERNAME = 'admin';
export const ADMIN_PASSWORD = 'correct-horse-battery-staple';

export interface TestContext {
  app: Express;
  repo: SqliteRepository;
  clock: ReturnType<typeof mutableClock>;
  config: AppConfig;
  tracker: FailedAttemptTracker;
  publicKeyPem: string;
  close(): void;
  createKey(options?: {
    durationDays?: number | null;
    maxDevices?: number;
    enabled?: boolean;
    expiresAt?: number | null;
    userId?: number | null;
  }): { id: number; key: string };
  createAdmin(username?: string, password?: string): Promise<number>;
  login(agent: ReturnType<typeof request.agent>): Promise<void>;
}

export function createTestContext(): TestContext {
  const { privateKey, publicKey } = generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
  const dir = mkdtempSync(join(tmpdir(), 'drip-test-'));
  const receiptPath = join(dir, 'receipt-private.pem');
  writeFileSync(receiptPath, privateKey.export({ type: 'pkcs8', format: 'pem' }).toString());

  const db = openDatabase(':memory:');
  const repo = new SqliteRepository(db);
  const clock = mutableClock(1_700_000_000);

  const config: AppConfig = {
    nodeEnv: 'test',
    port: 0,
    databasePath: ':memory:',
    keyPepper: Buffer.alloc(32, 7),
    adminJwtSecret: Buffer.alloc(48, 9),
    receiptPrivateKeyPath: receiptPath,
    cookieSecure: false,
    trustProxy: false,
    appMinVersionCode: 1,
    appLatestVersionCode: 9,
    maintenance: false,
    licenseRateLimit: { windowMs: 10 * 60_000, max: 10_000 },
    failedActivationLimit: { windowMs: 15 * 60_000, max: 5 },
    adminLoginIpLimit: { windowMs: 15 * 60_000, max: 10_000 },
  };

  const tracker = new FailedAttemptTracker(config.failedActivationLimit, clock);
  const app = createApp({ config, repo, clock, tracker });

  const context: TestContext = {
    app,
    repo,
    clock,
    config,
    tracker,
    publicKeyPem: publicKey.export({ type: 'spki', format: 'pem' }).toString(),
    close: () => db.close(),
    createKey(options = {}) {
      const plaintext = generateKey();
      const normalized = normalizeKey(plaintext);
      if (!normalized) throw new Error('generated key failed normalization');
      const now = clock.now();
      const id = repo.insertKey({
        key_hash: keyHash(config.keyPepper, normalized),
        key_prefix: keyPrefix(normalized),
        user_id: options.userId ?? null,
        enabled: options.enabled === false ? 0 : 1,
        max_devices: options.maxDevices ?? 1,
        duration_days: options.durationDays ?? null,
        expires_at: options.expiresAt ?? null,
        note: null,
        created_by: null,
        created_at: now,
        updated_at: now,
      });
      return { id, key: plaintext };
    },
    async createAdmin(username = ADMIN_USERNAME, password = ADMIN_PASSWORD) {
      const hash = await hashPassword(password);
      return repo.insertAdmin(username, hash, clock.now());
    },
    async login(agent) {
      await agent
        .post('/api/v1/admin/login')
        .set('X-Requested-With', 'drip-admin')
        .send({ username: ADMIN_USERNAME, password: ADMIN_PASSWORD })
        .expect(200);
    },
  };

  return context;
}

export function newDeviceId(): string {
  return randomUUID();
}

export function activationBody(key: string, deviceId: string, label?: string) {
  return {
    key,
    deviceId,
    appVersionCode: 1,
    ...(label ? { deviceLabel: label } : {}),
  };
}
