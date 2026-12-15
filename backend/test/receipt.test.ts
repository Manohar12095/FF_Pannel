import { describe, expect, it } from 'vitest';
import { ReceiptSigner, verifyReceipt, type ReceiptPayload } from '../src/licenses/receipt.js';
import { createTestContext } from './helpers.js';

describe('receipts', () => {
  it('signs a payload that verifies with the public key', () => {
    const ctx = createTestContext();
    try {
      const signer = new ReceiptSigner(ctx.config.receiptPrivateKeyPath);
      expect(signer.publicKeyPem).toContain('BEGIN PUBLIC KEY');

      const payload: ReceiptPayload = {
        keyPrefix: 'DRIP-AB12',
        deviceHash: 'a'.repeat(64),
        expiresAt: 1_800_000_000,
        serverTime: 1_700_000_000,
        status: 'ACTIVE',
      };
      const receipt = signer.signReceipt(payload);
      const verified = verifyReceipt(receipt, ctx.publicKeyPem);
      expect(verified).toEqual(payload);
    } finally {
      ctx.close();
    }
  });

  it('rejects a tampered payload and a tampered signature', () => {
    const ctx = createTestContext();
    try {
      const signer = new ReceiptSigner(ctx.config.receiptPrivateKeyPath);
      const receipt = signer.signReceipt({
        keyPrefix: 'DRIP-AB12',
        deviceHash: 'b'.repeat(64),
        expiresAt: null,
        serverTime: 1_700_000_000,
        status: 'ACTIVE',
      });
      const [body, signature] = receipt.split('.');
      expect(body).toBeDefined();
      expect(signature).toBeDefined();

      const decoded = JSON.parse(Buffer.from(body as string, 'base64url').toString('utf8'));
      decoded.deviceHash = 'c'.repeat(64);
      const forgedBody = Buffer.from(JSON.stringify(decoded), 'utf8').toString('base64url');
      expect(verifyReceipt(`${forgedBody}.${signature}`, ctx.publicKeyPem)).toBeNull();

      const brokenSignature = signature as string;
      const flipped = `${brokenSignature.slice(0, -2)}${brokenSignature.slice(-2) === 'AA' ? 'BB' : 'AA'}`;
      expect(verifyReceipt(`${body}.${flipped}`, ctx.publicKeyPem)).toBeNull();
    } finally {
      ctx.close();
    }
  });
});
