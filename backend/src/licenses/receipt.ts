import { createPrivateKey, createPublicKey, sign, verify, type KeyObject } from 'node:crypto';
import { readFileSync } from 'node:fs';

/**
 * Receipt format: base64url(payloadJson) + "." + base64url(ES256 DER signature).
 * The signature covers the ASCII bytes of the first segment, so the client verifies exactly
 * the string it received (Android: java.security.Signature "SHA256withECDSA").
 */
export interface ReceiptPayload {
  keyPrefix: string;
  deviceHash: string;
  expiresAt: number | null;
  serverTime: number;
  status: string;
}

export class ReceiptSigner {
  private readonly privateKey: KeyObject;

  constructor(privateKeyPath: string) {
    this.privateKey = createPrivateKey(readFileSync(privateKeyPath, 'utf8'));
    if (this.privateKey.asymmetricKeyType !== 'ec') {
      throw new Error('Receipt key must be an EC P-256 key');
    }
  }

  get publicKeyPem(): string {
    return createPublicKey(this.privateKey).export({ type: 'spki', format: 'pem' }).toString();
  }

  signReceipt(payload: ReceiptPayload): string {
    const body = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
    const signature = sign('sha256', Buffer.from(body, 'utf8'), {
      key: this.privateKey,
      dsaEncoding: 'der',
    });
    return `${body}.${signature.toString('base64url')}`;
  }
}

/** Test helper: verifies a receipt the same way the Android client does. */
export function verifyReceipt(receipt: string, publicKeyPem: string): ReceiptPayload | null {
  const [body, sig] = receipt.split('.');
  if (!body || !sig) return null;
  const ok = verify(
    'sha256',
    Buffer.from(body, 'utf8'),
    { key: publicKeyPem, dsaEncoding: 'der' },
    Buffer.from(sig, 'base64url'),
  );
  if (!ok) return null;
  return JSON.parse(Buffer.from(body, 'base64url').toString('utf8')) as ReceiptPayload;
}
