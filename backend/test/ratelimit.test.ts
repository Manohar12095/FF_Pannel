import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import request from 'supertest';
import { FailedAttemptTracker } from '../src/middleware/rateLimit.js';
import { mutableClock } from '../src/clock.js';
import { activationBody, createTestContext, newDeviceId, type TestContext } from './helpers.js';

let ctx: TestContext;

beforeEach(() => {
  ctx = createTestContext();
});

afterEach(() => {
  ctx.close();
});

describe('failed activation limiting', () => {
  it('blocks after 5 failures for the same ip + key and releases after the window', async () => {
    const unknownKey = 'DRIP-2222-3333-4444-5555';
    for (let i = 0; i < 5; i += 1) {
      await request(ctx.app)
        .post('/api/v1/license/activate')
        .send(activationBody(unknownKey, newDeviceId()))
        .expect(404);
    }
    const blocked = await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(unknownKey, newDeviceId()))
      .expect(429);
    expect(blocked.body.error.code).toBe('RATE_LIMITED');

    ctx.clock.advance(15 * 60 + 1);
    await request(ctx.app)
      .post('/api/v1/license/activate')
      .send(activationBody(unknownKey, newDeviceId()))
      .expect(404);
  });

  it('does not block a valid activation after failures on a different key', async () => {
    const { key } = ctx.createKey();
    for (let i = 0; i < 5; i += 1) {
      await request(ctx.app)
        .post('/api/v1/license/activate')
        .send(activationBody('DRIP-2222-3333-4444-5555', newDeviceId()))
        .expect(404);
    }
    await request(ctx.app).post('/api/v1/license/activate').send(activationBody(key, newDeviceId())).expect(200);
  });
});

describe('FailedAttemptTracker', () => {
  it('prunes old entries and resets on demand', () => {
    const clock = mutableClock(1_700_000_000);
    const tracker = new FailedAttemptTracker({ windowMs: 1000, max: 2 }, clock);
    tracker.recordFailure('a');
    expect(tracker.isBlocked('a')).toBe(false);
    tracker.recordFailure('a');
    expect(tracker.isBlocked('a')).toBe(true);
    clock.advance(2);
    expect(tracker.isBlocked('a')).toBe(false);

    tracker.recordFailure('b');
    tracker.recordFailure('b');
    expect(tracker.isBlocked('b')).toBe(true);
    tracker.reset('b');
    expect(tracker.isBlocked('b')).toBe(false);
  });
});
