import { existsSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import cookieParser from 'cookie-parser';
import express, { type Express } from 'express';
import helmet from 'helmet';
import type { AppConfig } from './config.js';
import type { Clock } from './clock.js';
import type { Repository } from './db/repository.js';
import { LicenseService } from './licenses/service.js';
import { ReceiptSigner } from './licenses/receipt.js';
import { errorHandler, notFoundHandler } from './middleware/errors.js';
import { FailedAttemptTracker, limiter } from './middleware/rateLimit.js';
import { adminRoutes } from './routes/admin.js';
import { publicRoutes } from './routes/public.js';

export interface AppDeps {
  config: AppConfig;
  repo: Repository;
  clock: Clock;
  /** Injected in tests to control the failed-attempt window. */
  tracker?: FailedAttemptTracker;
}

function adminUiDir(): string {
  const here = dirname(fileURLToPath(import.meta.url));
  const candidates = [join(here, '..', 'admin-ui'), join(here, '..', '..', 'admin-ui')];
  for (const candidate of candidates) {
    if (existsSync(candidate)) return resolve(candidate);
  }
  return resolve('admin-ui');
}

export function createApp(deps: AppDeps): Express {
  const { config, repo, clock } = deps;
  const app = express();

  app.disable('x-powered-by');
  if (config.trustProxy) app.set('trust proxy', 1);

  app.use(
    helmet({
      contentSecurityPolicy: {
        useDefaults: false,
        directives: {
          'default-src': ["'self'"],
          'script-src': ["'self'"],
          'style-src': ["'self'"],
          'img-src': ["'self'", 'data:'],
          'connect-src': ["'self'"],
          'object-src': ["'none'"],
          'base-uri': ["'self'"],
          'form-action': ["'self'"],
          'frame-ancestors': ["'none'"],
          'upgrade-insecure-requests': config.nodeEnv === 'production' ? [] : null,
        },
      },
      crossOriginEmbedderPolicy: false,
    }),
  );
  app.use(cookieParser());
  app.use(express.json({ limit: '10kb' }));

  const api = express.Router();
  api.use((_req, res, next) => {
    res.setHeader('Cache-Control', 'no-store');
    next();
  });

  const signer = new ReceiptSigner(config.receiptPrivateKeyPath);
  const service = new LicenseService({ repo, pepper: config.keyPepper, clock, signer });
  const tracker = deps.tracker ?? new FailedAttemptTracker(config.failedActivationLimit, clock);

  api.use('/license', limiter(config.licenseRateLimit));
  api.use(publicRoutes({ config, service, tracker }));
  api.use('/admin', adminRoutes({ config, repo, clock }));

  app.use('/api/v1', api);

  const ui = adminUiDir();
  app.use('/admin', express.static(ui, { index: 'index.html', extensions: ['html'] }));
  app.get('/', (_req, res) => {
    res.redirect('/admin');
  });

  app.use(notFoundHandler);
  app.use(errorHandler);
  return app;
}
