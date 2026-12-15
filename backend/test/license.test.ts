import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import request from 'supertest';
import { DAY } from '../src/clock.js';
import { keyHash } from '../src/domain/keys.js';
import { activationBody, createTestContext, newDeviceId, type TestContext } from './helpers.js';

let ctx: TestContext;

beforeEach(() => {
  ctx = createTestContext();
});

afterEach(() => {
  ctx.close();
});

describe('license API', () => {
  it('reports health and app config', async () => {
    await request(ctx.app).get('/api/v1/health').expect(200, { ok: true });
    const config = await request(ctx.app).get('/api/v1/app/config').expect(200);
    expect(config.body).toMatchObject({
      minSupportedVersionCode: 1,
      latestVersionCode: 9,
      maintenance: false,
      message: null,
    });
  });

  it('activates a fresh key and returns a receipt', async () => {
    const { key } = ctx.createKey();
    const deviceId = newDeviceId();
    const response = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(key, deviceId, 'Pixel 7'))
      .expect(200);

    expect(response.body.status).toBe('ACTIVE');
    expect(response.body.keyPrefix).toMatch(/^DRIP-[0-9A-Z]{4}$/);
    expect(response.body.devices).toEqual({ used: 1, max: 1 });
    expect(response.body.expiresAt).toBeNull();
    expect(typeof response.body.receipt).toBe('string');
    expect(response.body.receipt.split('.')).toHaveLength(2);

    const row = ctx.repo.findKeyById(ctx.repo.findKeyByHash(keyHash(ctx.config.keyPepper, key))?.id ?? 0);
    expect(row?.first_activated_at).toBe(ctx.clock.now());
  });

  it('keeps one binding when the same device activates twice', async () => {
    const { key, id } = ctx.createKey();
    const deviceId = newDeviceId();
    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, deviceId)).expect(200);
    const firstActivated = ctx.clock.now();
    ctx.clock.advance(3600);
    const second = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(key, deviceId))
      .expect(200);

    expect(second.body.devices).toEqual({ used: 1, max: 1 });
    expect(ctx.repo.countBindings(id)).toBe(1);
    expect(ctx.repo.findKeyById(id)?.first_activated_at).toBe(firstActivated);
  });

  it('sets duration-based expiry once, at first activation', async () => {
    const { key, id } = ctx.createKey({ durationDays: 30 });
    const deviceId = newDeviceId();
    ctx.clock.advance(1000);
    const firstActivationTime = ctx.clock.now();

    const response = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(key, deviceId))
      .expect(200);
    expect(response.body.expiresAt).toBe(firstActivationTime + 30 * DAY);

    ctx.clock.advance(5000);
    const again = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(key, deviceId))
      .expect(200);
    expect(again.body.expiresAt).toBe(firstActivationTime + 30 * DAY);
    expect(ctx.repo.findKeyById(id)?.expires_at).toBe(firstActivationTime + 30 * DAY);
  });

  it('enforces the device limit and lets exactly one of two concurrent activations win', async () => {
    const { key, id } = ctx.createKey({ maxDevices: 1 });
    const [a, b] = await Promise.all([
      request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, newDeviceId())),
      request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, newDeviceId())),
    ]);
    const codes = [a.status, b.status].sort();
    expect(codes).toEqual([200, 403]);
    expect(ctx.repo.countBindings(id)).toBe(1);
  });

  it('rejects disabled and expired keys', async () => {
    const disabled = ctx.createKey({ enabled: false });
    const expired = ctx.createKey({ expiresAt: ctx.clock.now() });
    const disabledResponse = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(disabled.key, newDeviceId()))
      .expect(403);
    expect(disabledResponse.body.error.code).toBe('KEY_DISABLED');

    const expiredResponse = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(expired.key, newDeviceId()))
      .expect(403);
    expect(expiredResponse.body.error.code).toBe('KEY_EXPIRED');
  });

  it('returns the same KEY_INVALID for unknown and malformed keys', async () => {
    const unknown = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody('DRIP-2222-3333-4444-5555', newDeviceId()))
      .expect(404);
    const malformed = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody('DRIP-XXXX', newDeviceId()))
      .expect(404);
    expect(unknown.body.error.code).toBe('KEY_INVALID');
    expect(malformed.body.error).toEqual(unknown.body.error);
  });

  it('validates without creating a binding', async () => {
    const { key, id } = ctx.createKey();
    const bound = newDeviceId();
    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, bound)).expect(200);

    const unbound = await request(ctx.app)
      .post('/api/v1/license/validate')
      .send(activationBody(key, newDeviceId()))
      .expect(403);
    expect(unbound.body.error.code).toBe('DEVICE_NOT_BOUND');
    expect(ctx.repo.countBindings(id)).toBe(1);

    const ok = await request(ctx.app).post('/api/v1/license/validate').send(activationBody(key, bound)).expect(200);
    expect(ok.body.status).toBe('ACTIVE');
  });

  it('deactivates a device and then rejects validation for it', async () => {
    const { key } = ctx.createKey();
    const deviceId = newDeviceId();
    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, deviceId)).expect(200);
    await request(ctx.app).post('/api/v1/license/deactivate').send({ key, deviceId }).expect(200);
    const response = await request(ctx.app)
      .post('/api/v1/license/validate')
      .send(activationBody(key, deviceId))
      .expect(403);
    expect(response.body.error.code).toBe('DEVICE_NOT_BOUND');
  });

  it('accepts keys typed in lower case with spaces', async () => {
    const { key } = ctx.createKey();
    const messy = `  ${key.toLowerCase().replace(/-/g, ' ')} `;
    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(messy, newDeviceId())).expect(200);
  });
});
