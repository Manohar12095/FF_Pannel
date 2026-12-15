import { createHmac, randomInt, timingSafeEqual } from 'node:crypto';
import { DAY } from '../clock.js';
import type { KeyRow, KeyStatus } from '../db/types.js';

/** Crockford base32: no I, L, O, U. */
export const KEY_ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
export const KEY_GROUPS = 4;
export const KEY_GROUP_LENGTH = 4;
export const KEY_LENGTH = KEY_GROUPS * KEY_GROUP_LENGTH; // 16 chars = 80 bits

export const KEY_FORMAT_REGEX = /^DRIP(-[0-9A-HJKMNP-TV-Z]{4}){4}$/;

/** Normalizes user input: case, spaces, dashes, O->0, I/L->1. Returns null when unusable. */
export function normalizeKey(input: string): string | null {
  if (typeof input !== 'string') return null;
  const cleaned = input
    .toUpperCase()
    .replace(/[^0-9A-Z]/g, '')
    .replace(/^DRIP/, '')
    .replace(/O/g, '0')
    .replace(/[IL]/g, '1');
  if (cleaned.length !== KEY_LENGTH) return null;
  for (const char of cleaned) {
    if (!KEY_ALPHABET.includes(char)) return null;
  }
  const groups: string[] = [];
  for (let i = 0; i < KEY_GROUPS; i += 1) {
    groups.push(cleaned.slice(i * KEY_GROUP_LENGTH, (i + 1) * KEY_GROUP_LENGTH));
  }
  return `DRIP-${groups.join('-')}`;
}

/** Generates one key with crypto.randomInt (no modulo bias). */
export function generateKey(): string {
  let chars = '';
  for (let i = 0; i < KEY_LENGTH; i += 1) {
    chars += KEY_ALPHABET[randomInt(0, KEY_ALPHABET.length)];
  }
  const groups: string[] = [];
  for (let i = 0; i < KEY_GROUPS; i += 1) {
    groups.push(chars.slice(i * KEY_GROUP_LENGTH, (i + 1) * KEY_GROUP_LENGTH));
  }
  return `DRIP-${groups.join('-')}`;
}

/** HMAC-SHA256(pepper, normalizedKey) as hex. The plaintext key is never stored. */
export function keyHash(pepper: Buffer, normalizedKey: string): string {
  return createHmac('sha256', pepper).update(normalizedKey, 'utf8').digest('hex');
}

/** HMAC-SHA256(pepper, deviceId) as hex. deviceId is a random UUID, not a hardware id. */
export function deviceHash(pepper: Buffer, deviceId: string): string {
  return createHmac('sha256', pepper).update(deviceId, 'utf8').digest('hex');
}

/** Display-only prefix, e.g. DRIP-AB12. */
export function keyPrefix(normalizedKey: string): string {
  return normalizedKey.slice(0, 'DRIP-'.length + KEY_GROUP_LENGTH);
}

/** Constant-time compare for hex digests. */
export function safeEqualHex(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  const bufA = Buffer.from(a, 'hex');
  const bufB = Buffer.from(b, 'hex');
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

/** Derived status; never stored (docs/BACKEND_API.md section 2). */
export function deriveStatus(row: Pick<KeyRow, 'enabled' | 'expires_at' | 'first_activated_at'>, now: number): KeyStatus {
  if (row.enabled === 0) return 'DISABLED';
  if (row.expires_at !== null && row.expires_at <= now) return 'EXPIRED';
  if (row.first_activated_at === null) return 'UNUSED';
  return 'ACTIVE';
}

/** Expiry computed at first activation when the key was created with a duration. */
export function expiryForActivation(
  row: Pick<KeyRow, 'expires_at' | 'duration_days'>,
  now: number,
): number | null {
  if (row.expires_at !== null) return row.expires_at;
  if (row.duration_days !== null) return now + row.duration_days * DAY;
  return null;
}
