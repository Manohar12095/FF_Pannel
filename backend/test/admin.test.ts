import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import request from 'supertest';
import { keyHash, normalizeKey } from '../src/domain/keys.js';
import { ADMIN_PASSWORD, ADMIN_USERNAME, activationBody, createTestContext, newDeviceId, type TestContext } from './helpers.js';

let ctx: TestContext;

beforeEach(async () => {
  ctx = createTestContext();
  await ctx.createAdmin();
});

afterEach(() => {
  ctx.close();
});

const CSRF = { 'X-Requested-With': 'drip-admin' };

describe('admin auth', () => {
  it('rejects login without the CSRF header', async () => {
    const response = await request(ctx.app)
      .post('/api/v1/admin/login')
      .send({ username: ADMIN_USERNAME, password: ADMIN_PASSWORD })
      .expect(403);
    expect(response.body.error.code).toBe('FORBIDDEN');
  });

  it('rejects unknown users and wrong passwords with the same generic message', async () => {
    const unknown = await request(ctx.app)
      .post('/api/v1/admin/login')
      .set(CSRF)
      .send({ username: 'nobody', password: 'whatever-123456' })
      .expect(401);
    const wrong = await request(ctx.app)
      .post('/api/v1/admin/login')
      .set(CSRF)
      .send({ username: ADMIN_USERNAME, password: 'wrong-password' })
      .expect(401);
    expect(unknown.body.error.message).toBe(wrong.body.error.message);
  });

  it('locks the account for 15 minutes after 5 failures', async () => {
    for (let i = 0; i < 5; i += 1) {
      await request(ctx.app)
        .post('/api/v1/admin/login')
        .set(CSRF)
        .send({ username: ADMIN_USERNAME, password: `wrong-${i}` })
        .expect(401);
    }
    await request(ctx.app)
      .post('/api/v1/admin/login')
      .set(CSRF)
      .send({ username: ADMIN_USERNAME, password: ADMIN_PASSWORD })
      .expect(401);

    ctx.clock.advance(15 * 60 + 1);
    await request(ctx.app)
      .post('/api/v1/admin/login')
      .set(CSRF)
      .send({ username: ADMIN_USERNAME, password: ADMIN_PASSWORD })
      .expect(200);
  });

  it('requires the session cookie for admin routes', async () => {
    await request(ctx.app).get('/api/v1/admin/me').expect(401);
    await request(ctx.app).get('/api/v1/admin/stats').expect(401);
  });

  it('signs in, reads the session and signs out', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    const me = await agent.get('/api/v1/admin/me').expect(200);
    expect(me.body.admin.username).toBe(ADMIN_USERNAME);
    await agent.post('/api/v1/admin/logout').set(CSRF).send({}).expect(200);
    await agent.get('/api/v1/admin/me').expect(401);
  });
});

describe('admin keys', () => {
  it('generates plaintext keys once and stores only the hash', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);

    const created = await agent
      .post('/api/v1/admin/keys')
      .set(CSRF)
      .send({ count: 3, maxDevices: 2, durationDays: 30, note: 'beta batch' })
      .expect(201);

    expect(created.body.keys).toHaveLength(3);
    for (const entry of created.body.keys) {
      expect(entry.key).toMatch(/^DRIP(-[0-9A-Z]{4}){4}$/);
      expect(entry.keyPrefix).toBe(entry.key.slice(0, 9));
      const normalized = normalizeKey(entry.key);
      expect(normalized).not.toBeNull();
      const row = ctx.repo.findKeyByHash(keyHash(ctx.config.keyPepper, normalized as string));
      expect(row).not.toBeNull();
      expect(JSON.stringify(row)).not.toContain(entry.key);
      expect(row?.max_devices).toBe(2);
      expect(row?.duration_days).toBe(30);
    }

    const list = await agent.get('/api/v1/admin/keys').expect(200);
    expect(list.body.total).toBe(3);
    expect(JSON.stringify(list.body)).not.toContain(created.body.keys[0].key);
  });

  it('activates a generated key', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    const created = await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 1, maxDevices: 1 }).expect(201);
    const key = created.body.keys[0].key as string;

    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, newDeviceId())).expect(200);
  });

  it('writes an audit row for every mutation', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 1, maxDevices: 1 }).expect(201);

    const audit = await agent.get('/api/v1/admin/audit').expect(200);
    expect(audit.body.total).toBeGreaterThanOrEqual(1);
    expect(audit.body.entries[0].action).toBe('key.create');
    expect(audit.body.entries[0].ip).toBeTruthy();
  });

  it('disables a key, then activation fails; device reset unbinds devices', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    const created = await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 1, maxDevices: 2 }).expect(201);
    const entry = created.body.keys[0];
    const deviceId = newDeviceId();
    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(entry.key, deviceId)).expect(200);

    const detail = await agent.get(`/api/v1/admin/keys/${entry.id}`).expect(200);
    expect(detail.body.key.devicesUsed).toBe(1);
    expect(detail.body.devices).toHaveLength(1);

    await agent.post(`/api/v1/admin/keys/${entry.id}/devices/reset`).set(CSRF).send({}).expect(200);
    expect(ctx.repo.countBindings(entry.id)).toBe(0);

    await agent.patch(`/api/v1/admin/keys/${entry.id}`).set(CSRF).send({ enabled: false }).expect(200);
    const blocked = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(entry.key, newDeviceId()))
      .expect(403);
    expect(blocked.body.error.code).toBe('KEY_DISABLED');
  });

  it('removes a single device binding', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    const created = await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 1, maxDevices: 2 }).expect(201);
    const entry = created.body.keys[0];
    await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(entry.key, newDeviceId(), 'Phone A'))
      .expect(200);
    const detail = await agent.get(`/api/v1/admin/keys/${entry.id}`).expect(200);
    const bindingId = detail.body.devices[0].id;

    await agent.delete(`/api/v1/admin/keys/${entry.id}/devices/${bindingId}`).set(CSRF).expect(200);
    expect(ctx.repo.countBindings(entry.id)).toBe(0);
  });

  it('reports stats', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 2, maxDevices: 1 }).expect(201);
    const stats = await agent.get('/api/v1/admin/stats').expect(200);
    expect(stats.body.keys.total).toBe(2);
    expect(stats.body.keys.unused).toBe(2);
  });

  it('manages users and binds keys to them', async () => {
    const agent = request.agent(ctx.app);
    await ctx.login(agent);
    const user = await agent.post('/api/v1/admin/users').set(CSRF).send({ displayName: 'Alex' }).expect(201);
    const userId = user.body.id as number;
    const created = await agent
      .post('/api/v1/admin/keys')
      .set(CSRF)
      .send({ count: 1, maxDevices: 1, userId })
      .expect(201);
    const list = await agent.get('/api/v1/admin/keys').expect(200);
    expect(list.body.keys[0].userDisplayName).toBe('Alex');
    await agent
      .patch(`/api/v1/admin/users/${userId}`)
      .set(CSRF)
      .send({ notes: 'beta tester' })
      .expect(200);
    await agent.post('/api/v1/admin/keys').set(CSRF).send({ count: 1, maxDevices: 1, userId: 9999 }).expect(404);
  });
});
