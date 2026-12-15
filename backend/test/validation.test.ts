import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import request from 'supertest';
import { ADMIN_PASSWORD, ADMIN_USERNAME, activationBody, createTestContext, newDeviceId, type TestContext } from './helpers.js';

let ctx: TestContext;

beforeEach(() => {
  ctx = createTestContext();
});

afterEach(() => {
  ctx.close();
});

const CSRF = { 'X-Requested-With': 'drip-admin' };

describe('input validation', () => {
  it('rejects unknown fields on the license body', async () => {
    const { key } = ctx.createKey();
    const response = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send({ ...activationBody(key, newDeviceId()), extra: 'nope' })
      .expect(400);
    expect(response.body.error.code).toBe('VALIDATION');
  });

  it('rejects a non-uuid device id', async () => {
    const { key } = ctx.createKey();
    const response = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send({ key, deviceId: 'device-1', appVersionCode: 1 })
      .expect(400);
    expect(response.body.error.code).toBe('VALIDATION');
  });

  it('rejects a missing app version', async () => {
    const { key } = ctx.createKey();
    await request(ctx.app)
      .post('/api/v1/license/validate')
      .send({ key, deviceId: newDeviceId() })
      .expect(400);
  });

  it('rejects an unknown status filter on the admin list', async () => {
    await ctx.createAdmin();
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    const response = await agent.get('/api/v1/admin/keys?status=BOGUS').expect(400);
    expect(response.body.error.code).toBe('VALIDATION');
  });

  it('rejects out-of-range key creation input', async () => {
    await ctx.createAdmin();
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 0, maxDevices: 1 }).expect(400);
    await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 101, maxDevices: 1 }).expect(400);
    await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 1, maxDevices: 9 }).expect(400);
    await agent
      .post('/api/v1/admin/keys')
      .set(CSRF)
      .send({ count: 1, maxDevices: 1, expiresAt: 2_000_000_000, durationDays: 30 })
      .expect(400);
  });

  it('validates the admin password length on creation input shape', async () => {
    const response = await request(ctx.app)
      .post('/api/v1/admin/login')
      .set(CSRF)
      .send({ username: ADMIN_USERNAME, password: ADMIN_PASSWORD, remember: true })
      .expect(400);
    expect(response.body.error.code).toBe('VALIDATION');
  });
});
