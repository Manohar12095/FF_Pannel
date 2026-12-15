import { Router } from 'express';
import { z } from 'zod';
import type { AppConfig } from '../config.js';
import { AppError } from '../errors.js';
import { keyHash, normalizeKey } from '../domain/keys.js';
import type { LicenseRequest, LicenseService } from '../licenses/service.js';
import type { FailedAttemptTracker } from '../middleware/rateLimit.js';
import { validateBody } from '../middleware/validation.js';

const licenseBody = z
  .object({
    key: z.string().min(8).max(64),
    deviceId: z.string().uuid(),
    deviceLabel: z.string().max(40).nullish(),
    appVersionCode: z.number().int().min(1).max(2_000_000_000),
  })
  .strict();

const deactivateBody = z
  .object({
    key: z.string().min(8).max(64),
    deviceId: z.string().uuid(),
  })
  .strict();

export interface PublicRouteDeps {
  config: AppConfig;
  service: LicenseService;
  tracker: FailedAttemptTracker;
}

/** Public mobile API: health, app config, license activate/validate/deactivate. */
export function publicRoutes(deps: PublicRouteDeps): Router {
  const router = Router();
  const { config, service, tracker } = deps;

  router.get('/health', (_req, res) => {
    res.json({ ok: true });
  });

  router.get('/app/config', (_req, res) => {
    res.json({
      minSupportedVersionCode: config.appMinVersionCode,
      latestVersionCode: config.appLatestVersionCode,
      maintenance: config.maintenance,
      message: config.maintenance ? 'Scheduled maintenance in progress.' : null,
    });
  });

  const attemptKeyFor = (ip: string, rawKey: string): string => {
    const normalized = normalizeKey(rawKey);
    return `${ip}:${keyHash(config.keyPepper, normalized ?? 'DRIP-0000-0000-0000-0000')}`;
  };

  router.post('/license/activate', validateBody(licenseBody), (req, res, next) => {
    try {
      if (config.maintenance) throw new AppError('MAINTENANCE');
      const body = req.body as LicenseRequest;
      const ip = req.ip ?? 'unknown';
      const attemptKey = attemptKeyFor(ip, body.key);
      if (tracker.isBlocked(attemptKey)) throw new AppError('RATE_LIMITED');
      try {
        const response = service.activate(body);
        tracker.reset(attemptKey);
        res.json(response);
      } catch (error) {
        if (error instanceof AppError) tracker.recordFailure(attemptKey);
        throw error;
      }
    } catch (error) {
      next(error);
    }
  });

  router.post('/license/validate', validateBody(licenseBody), (req, res, next) => {
    try {
      if (config.maintenance) throw new AppError('MAINTENANCE');
      res.json(service.validate(req.body as LicenseRequest));
    } catch (error) {
      next(error);
    }
  });

  router.post('/license/deactivate', validateBody(deactivateBody), (req, res, next) => {
    try {
      const body = req.body as { key: string; deviceId: string };
      res.json(service.deactivate(body));
    } catch (error) {
      next(error);
    }
  });

  return router;
}
