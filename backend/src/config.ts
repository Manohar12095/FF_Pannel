/**
 * Runtime configuration. The server refuses to start when a secret is missing or too short
 * (docs/BACKEND_API.md section 1). Values come from the environment or backend/.env.
 */
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

export interface AppConfig {
  nodeEnv: 'development' | 'production' | 'test';
  port: number;
  databasePath: string;
  keyPepper: Buffer;
  adminJwtSecret: Buffer;
  receiptPrivateKeyPath: string;
  cookieSecure: boolean;
  trustProxy: boolean;
  appMinVersionCode: number;
  appLatestVersionCode: number;
  maintenance: boolean;
  /** When set, license routes are throttled to this many requests per window per IP. */
  licenseRateLimit: { windowMs: number; max: number };
  /** Failed activations allowed per (ip + key hash) inside the window before 429. */
  failedActivationLimit: { windowMs: number; max: number };
  adminLoginIpLimit: { windowMs: number; max: number };
}

export class ConfigError extends Error {}

function need(env: NodeJS.ProcessEnv, name: string): string {
  const value = env[name];
  if (!value || value.trim() === '') {
    throw new ConfigError(`Missing required environment variable ${name}`);
  }
  return value.trim();
}

function secret(env: NodeJS.ProcessEnv, name: string): Buffer {
  const raw = need(env, name);
  let buf: Buffer;
  try {
    buf = Buffer.from(raw, 'base64');
  } catch {
    throw new ConfigError(`${name} must be base64 encoded`);
  }
  if (buf.length < 32) {
    throw new ConfigError(`${name} must decode to at least 32 bytes (got ${buf.length})`);
  }
  return buf;
}

function int(env: NodeJS.ProcessEnv, name: string, fallback: number): number {
  const raw = env[name];
  if (raw === undefined || raw.trim() === '') return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isFinite(parsed)) throw new ConfigError(`${name} must be an integer`);
  return parsed;
}

function bool(env: NodeJS.ProcessEnv, name: string, fallback: boolean): boolean {
  const raw = env[name];
  if (raw === undefined || raw.trim() === '') return fallback;
  return raw.trim() === 'true' || raw.trim() === '1';
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): AppConfig {
  const nodeEnv = (env.NODE_ENV ?? 'development') as AppConfig['nodeEnv'];
  const receiptPrivateKeyPath = resolve(need(env, 'RECEIPT_PRIVATE_KEY_PATH'));
  try {
    readFileSync(receiptPrivateKeyPath, 'utf8');
  } catch {
    throw new ConfigError(`Cannot read RECEIPT_PRIVATE_KEY_PATH at ${receiptPrivateKeyPath}`);
  }

  const config: AppConfig = {
    nodeEnv,
    port: int(env, 'PORT', 8787),
    databasePath: resolve(env.DATABASE_PATH?.trim() || './data/drip.db'),
    keyPepper: secret(env, 'KEY_PEPPER'),
    adminJwtSecret: secret(env, 'ADMIN_JWT_SECRET'),
    receiptPrivateKeyPath,
    cookieSecure: bool(env, 'COOKIE_SECURE', nodeEnv === 'production'),
    trustProxy: bool(env, 'TRUST_PROXY', false),
    appMinVersionCode: int(env, 'APP_MIN_VERSION_CODE', 1),
    appLatestVersionCode: int(env, 'APP_LATEST_VERSION_CODE', 1),
    maintenance: bool(env, 'MAINTENANCE', false),
    licenseRateLimit: { windowMs: 10 * 60_000, max: 20 },
    failedActivationLimit: { windowMs: 15 * 60_000, max: 5 },
    adminLoginIpLimit: { windowMs: 15 * 60_000, max: 10 },
  };

  if (nodeEnv === 'production' && !config.cookieSecure) {
    throw new ConfigError('COOKIE_SECURE must be true in production');
  }
  return config;
}

/** Loads backend/.env (if present) then process.env. Node >= 20.12 has process.loadEnvFile. */
export function loadDotEnvIfPresent(): void {
  try {
    process.loadEnvFile();
  } catch {
    // No .env file: environment variables are used as-is.
  }
}
