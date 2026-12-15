import type { NextFunction, Request, RequestHandler, Response } from 'express';
import { jwtVerify, SignJWT } from 'jose';
import { AppError } from '../errors.js';

export const ADMIN_COOKIE = 'drip_admin';
export const ADMIN_COOKIE_PATH = '/api/v1/admin';
export const ADMIN_SESSION_SECONDS = 8 * 60 * 60;

export interface AdminClaims {
  adminId: number;
  username: string;
}

export async function signAdminToken(secret: Buffer, admin: AdminClaims): Promise<string> {
  return await new SignJWT({ username: admin.username })
    .setProtectedHeader({ alg: 'HS256' })
    .setSubject(String(admin.adminId))
    .setIssuedAt()
    .setExpirationTime(`${ADMIN_SESSION_SECONDS}s`)
    .sign(new Uint8Array(secret));
}

export async function verifyAdminToken(secret: Buffer, token: string): Promise<AdminClaims | null> {
  try {
    const { payload } = await jwtVerify(token, new Uint8Array(secret), { algorithms: ['HS256'] });
    const adminId = Number.parseInt(payload.sub ?? '', 10);
    const username = typeof payload.username === 'string' ? payload.username : '';
    if (!Number.isFinite(adminId) || username === '') return null;
    return { adminId, username };
  } catch {
    return null;
  }
}

/** Cookie session guard for every admin API route. */
export function adminAuth(secret: Buffer): RequestHandler {
  return (req: Request, res: Response, next: NextFunction) => {
    void (async () => {
      const token = (req as Request & { cookies?: Record<string, string> }).cookies?.[ADMIN_COOKIE];
      if (!token) {
        next(new AppError('UNAUTHORIZED'));
        return;
      }
      const claims = await verifyAdminToken(secret, token);
      if (!claims) {
        next(new AppError('UNAUTHORIZED'));
        return;
      }
      res.locals.admin = claims;
      next();
    })();
  };
}

/** CSRF defence on top of SameSite=Strict: JSON content type + custom header on every mutation. */
export const requireCsrf: RequestHandler = (req, res, next) => {
  if (req.method === 'GET' || req.method === 'HEAD' || req.method === 'OPTIONS') {
    next();
    return;
  }
  // A body-bearing request must be JSON (blocks cross-site simple form posts). A DELETE with no
  // body carries no content type at all, so only the custom header is required there.
  const contentLength = req.header('content-length');
  const hasBody = req.header('transfer-encoding') !== undefined || (contentLength !== undefined && contentLength !== '0');
  const contentType = req.header('content-type') ?? '';
  if (hasBody && !contentType.toLowerCase().includes('application/json')) {
    next(new AppError('FORBIDDEN', 'Content-Type must be application/json.'));
    return;
  }
  if (req.header('x-requested-with') !== 'drip-admin') {
    next(new AppError('FORBIDDEN', 'Missing X-Requested-With header.'));
    return;
  }
  void res;
  next();
};
