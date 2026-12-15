import type { RequestHandler } from 'express';
import rateLimit from 'express-rate-limit';
import type { Clock } from '../clock.js';
import { errorBody } from '../errors.js';

export interface LimitConfig {
  windowMs: number;
  max: number;
}

export function limiter(config: LimitConfig): RequestHandler {
  return rateLimit({
    windowMs: config.windowMs,
    max: config.max,
    standardHeaders: true,
    legacyHeaders: false,
    validate: { trustProxy: false, xForwardedForHeader: false },
    handler: (_req, res) => {
      res.status(429).json(errorBody('RATE_LIMITED', 'Too many requests. Try again later.'));
    },
  });
}

/**
 * Counts failed license attempts per (ip + key hash) without keeping the key itself.
 * Injectable clock so the window is testable.
 */
export class FailedAttemptTracker {
  private readonly hits = new Map<string, number[]>();
  private readonly config: LimitConfig;
  private readonly clock: Clock;

  constructor(config: LimitConfig, clock: Clock) {
    this.config = config;
    this.clock = clock;
  }

  private prune(key: string, nowMs: number): number[] {
    const cutoff = nowMs - this.config.windowMs;
    const kept = (this.hits.get(key) ?? []).filter((at) => at > cutoff);
    if (kept.length === 0) this.hits.delete(key);
    else this.hits.set(key, kept);
    return kept;
  }

  isBlocked(key: string): boolean {
    const nowMs = this.clock.now() * 1000;
    return this.prune(key, nowMs).length >= this.config.max;
  }

  recordFailure(key: string): void {
    const nowMs = this.clock.now() * 1000;
    const kept = this.prune(key, nowMs);
    kept.push(nowMs);
    this.hits.set(key, kept);
  }

  reset(key: string): void {
    this.hits.delete(key);
  }
}
