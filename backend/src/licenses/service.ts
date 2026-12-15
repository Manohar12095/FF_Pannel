import type { Clock } from '../clock.js';
import type { BindingRow, KeyRow } from '../db/types.js';
import type { Repository } from '../db/repository.js';
import { AppError } from '../errors.js';
import { deriveStatus, deviceHash as hashDevice, expiryForActivation, keyHash, keyPrefix, normalizeKey } from '../domain/keys.js';
import type { ReceiptSigner } from './receipt.js';

export interface LicenseRequest {
  key: string;
  deviceId: string;
  deviceLabel?: string | null;
  appVersionCode: number;
}

export interface LicenseResponse {
  status: 'ACTIVE';
  keyPrefix: string;
  user: { displayName: string } | null;
  expiresAt: number | null;
  serverTime: number;
  devices: { used: number; max: number };
  receipt: string;
}

export interface LicenseServiceDeps {
  repo: Repository;
  pepper: Buffer;
  clock: Clock;
  signer: ReceiptSigner;
}

export class LicenseService {
  private readonly repo: Repository;
  private readonly pepper: Buffer;
  private readonly clock: Clock;
  private readonly signer: ReceiptSigner;

  constructor(deps: LicenseServiceDeps) {
    this.repo = deps.repo;
    this.pepper = deps.pepper;
    this.clock = deps.clock;
    this.signer = deps.signer;
  }

  private assertUsable(row: KeyRow, now: number): void {
    if (row.enabled === 0) throw new AppError('KEY_DISABLED');
    if (row.expires_at !== null && row.expires_at <= now) throw new AppError('KEY_EXPIRED');
  }

  private response(row: KeyRow, binding: BindingRow, now: number): LicenseResponse {
    const used = this.repo.countBindings(row.id);
    const user = row.user_id !== null ? this.repo.findUser(row.user_id) : null;
    const status = deriveStatus(row, now);
    const receipt = this.signer.signReceipt({
      keyPrefix: row.key_prefix,
      deviceHash: binding.device_hash,
      expiresAt: row.expires_at,
      serverTime: now,
      status,
    });
    return {
      status: 'ACTIVE',
      keyPrefix: row.key_prefix,
      user: user ? { displayName: user.display_name } : null,
      expiresAt: row.expires_at,
      serverTime: now,
      devices: { used, max: row.max_devices },
      receipt,
    };
  }

  /** Activation is one BEGIN IMMEDIATE transaction so the device limit cannot be raced. */
  activate(request: LicenseRequest): LicenseResponse {
    const now = this.clock.now();
    const normalized = normalizeKey(request.key);
    if (!normalized) {
      keyHash(this.pepper, 'DRIP-0000-0000-0000-0000');
      throw new AppError('KEY_INVALID');
    }
    const hash = keyHash(this.pepper, normalized);
    const device = hashDevice(this.pepper, request.deviceId);

    return this.repo.transaction(() => {
      const row = this.repo.findKeyByHash(hash);
      if (!row) throw new AppError('KEY_INVALID');
      this.assertUsable(row, now);

      let binding = this.repo.findBinding(row.id, device);
      if (!binding) {
        const used = this.repo.countBindings(row.id);
        if (used >= row.max_devices) throw new AppError('DEVICE_LIMIT');
        const bindingId = this.repo.insertBinding(row.id, device, request.deviceLabel ?? null, now);
        const expiresAt = expiryForActivation(row, now);
        this.repo.updateKey(
          row.id,
          {
            first_activated_at: row.first_activated_at ?? now,
            expires_at: expiresAt,
          },
          now,
        );
        binding = {
          id: bindingId,
          key_id: row.id,
          device_hash: device,
          device_label: request.deviceLabel ?? null,
          first_seen_at: now,
          last_seen_at: now,
        };
      }

      this.repo.touchBinding(binding.id, now);
      this.repo.updateKey(row.id, {}, now);
      const fresh = this.repo.findKeyById(row.id) ?? row;
      return this.response(fresh, binding, now);
    });
  }

  /** Validation never creates a binding. */
  validate(request: LicenseRequest): LicenseResponse {
    const now = this.clock.now();
    const normalized = normalizeKey(request.key);
    if (!normalized) {
      keyHash(this.pepper, 'DRIP-0000-0000-0000-0000');
      throw new AppError('KEY_INVALID');
    }
    const hash = keyHash(this.pepper, normalized);
    const device = hashDevice(this.pepper, request.deviceId);

    const row = this.repo.findKeyByHash(hash);
    if (!row) throw new AppError('KEY_INVALID');
    this.assertUsable(row, now);

    const binding = this.repo.findBinding(row.id, device);
    if (!binding) throw new AppError('DEVICE_NOT_BOUND');

    this.repo.touchBinding(binding.id, now);
    this.repo.updateKey(row.id, {}, now);
    const fresh = this.repo.findKeyById(row.id) ?? row;
    return this.response(fresh, binding, now);
  }

  deactivate(request: { key: string; deviceId: string }): { ok: true } {
    const normalized = normalizeKey(request.key);
    if (!normalized) {
      keyHash(this.pepper, 'DRIP-0000-0000-0000-0000');
      throw new AppError('KEY_INVALID');
    }
    const hash = keyHash(this.pepper, normalized);
    const device = hashDevice(this.pepper, request.deviceId);

    const row = this.repo.findKeyByHash(hash);
    if (!row) throw new AppError('KEY_INVALID');
    const binding = this.repo.findBinding(row.id, device);
    if (!binding) throw new AppError('DEVICE_NOT_BOUND');
    this.repo.deleteBinding(row.id, binding.id);
    return { ok: true };
  }

  /** Used by admin tooling and tests. */
  peekPrefix(rawKey: string): string | null {
    const normalized = normalizeKey(rawKey);
    return normalized ? keyPrefix(normalized) : null;
  }
}
