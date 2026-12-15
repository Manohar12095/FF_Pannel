import { describe, expect, it } from 'vitest';
import {
  KEY_ALPHABET,
  deriveStatus,
  expiryForActivation,
  generateKey,
  keyHash,
  keyPrefix,
  normalizeKey,
} from '../src/domain/keys.js';
import { DAY } from '../src/clock.js';

describe('key format', () => {
  it('generates DRIP-XXXX-XXXX-XXXX-XXXX keys from Crockford base32 only', () => {
    for (let i = 0; i < 200; i += 1) {
      const key = generateKey();
      expect(key).toMatch(/^DRIP(-[0-9A-HJKMNP-TV-Z]{4}){4}$/);
      for (const char of key.replace(/-/g, '').replace('DRIP', '')) {
        expect(KEY_ALPHABET).toContain(char);
      }
    }
  });

  it('generates unique keys', () => {
    const keys = new Set(Array.from({ length: 500 }, () => generateKey()));
    expect(keys.size).toBe(500);
  });

  it('normalizes case, spaces, dashes and ambiguous characters', () => {
    expect(normalizeKey('drip-ab12-cd34-ef56-gh78')).toBe('DRIP-AB12-CD34-EF56-GH78');
    expect(normalizeKey(' DRIP AB12 CD34 EF56 GH78 ')).toBe('DRIP-AB12-CD34-EF56-GH78');
    // O -> 0
    expect(normalizeKey('DRIP-OOOO-OOOO-1111-1111')).toBe('DRIP-0000-0000-1111-1111');
    // I and L -> 1
    expect(normalizeKey('DRIP-IIII-LLLL-1111-1111')).toBe('DRIP-1111-1111-1111-1111');
  });

  it('rejects unusable keys', () => {
    expect(normalizeKey('DRIP-1234')).toBeNull();
    expect(normalizeKey('DRIP-AB12-CD34-EF56-GH7U')).toBeNull();
    expect(normalizeKey('')).toBeNull();
    expect(normalizeKey('not a key at all')).toBeNull();
  });

  it('hashes deterministically and depends on the pepper', () => {
    const key = 'DRIP-AB12-CD34-EF56-GH78';
    const pepperA = Buffer.alloc(32, 1);
    const pepperB = Buffer.alloc(32, 2);
    expect(keyHash(pepperA, key)).toBe(keyHash(pepperA, key));
    expect(keyHash(pepperA, key)).not.toBe(keyHash(pepperB, key));
    expect(keyHash(pepperA, key)).toMatch(/^[0-9a-f]{64}$/);
  });

  it('builds the display prefix from the first group', () => {
    expect(keyPrefix('DRIP-AB12-CD34-EF56-GH78')).toBe('DRIP-AB12');
  });
});

describe('status derivation', () => {
  const now = 1_700_000_000;

  it('is DISABLED when disabled, regardless of expiry', () => {
    expect(deriveStatus({ enabled: 0, expires_at: null, first_activated_at: now }, now)).toBe('DISABLED');
    expect(deriveStatus({ enabled: 0, expires_at: now + 100, first_activated_at: null }, now)).toBe('DISABLED');
  });

  it('is EXPIRED exactly at the expiry second', () => {
    expect(deriveStatus({ enabled: 1, expires_at: now, first_activated_at: now - 10 }, now)).toBe('EXPIRED');
    expect(deriveStatus({ enabled: 1, expires_at: now - 1, first_activated_at: now - 10 }, now)).toBe('EXPIRED');
    expect(deriveStatus({ enabled: 1, expires_at: now + 1, first_activated_at: now - 10 }, now)).toBe('ACTIVE');
  });

  it('is UNUSED before the first activation and ACTIVE after', () => {
    expect(deriveStatus({ enabled: 1, expires_at: null, first_activated_at: null }, now)).toBe('UNUSED');
    expect(deriveStatus({ enabled: 1, expires_at: null, first_activated_at: now }, now)).toBe('ACTIVE');
  });

  it('computes duration expiry at activation only when no absolute expiry exists', () => {
    expect(expiryForActivation({ expires_at: null, duration_days: 30 }, now)).toBe(now + 30 * DAY);
    expect(expiryForActivation({ expires_at: now + 5, duration_days: 30 }, now)).toBe(now + 5);
    expect(expiryForActivation({ expires_at: null, duration_days: null }, now)).toBeNull();
  });
});
