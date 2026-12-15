import type { NextFunction, Request, RequestHandler, Response } from 'express';
import type { ZodSchema } from 'zod';
import { AppError } from '../errors.js';

/** Parses a body/query with zod and replaces it with the typed result. Unknown fields are rejected. */
export function validateBody<T>(schema: ZodSchema<T>): RequestHandler {
  return (req: Request, _res: Response, next: NextFunction) => {
    const parsed = schema.safeParse(req.body);
    if (!parsed.success) {
      const first = parsed.error.issues[0];
      const detail = first ? `${first.path.join('.') || 'body'}: ${first.message}` : 'invalid body';
      next(new AppError('VALIDATION', detail));
      return;
    }
    req.body = parsed.data as Request['body'];
    next();
  };
}

export function validateQuery<T>(schema: ZodSchema<T>): RequestHandler {
  return (req: Request, _res: Response, next: NextFunction) => {
    const parsed = schema.safeParse(req.query);
    if (!parsed.success) {
      const first = parsed.error.issues[0];
      const detail = first ? `${first.path.join('.') || 'query'}: ${first.message}` : 'invalid query';
      next(new AppError('VALIDATION', detail));
      return;
    }
    req.query = parsed.data as Request['query'];
    next();
  };
}

/** Express 4 does not catch async rejections; wrap every async handler. */
export function asyncHandler(fn: (req: Request, res: Response, next: NextFunction) => Promise<void>): RequestHandler {
  return (req, res, next) => {
    fn(req, res, next).catch(next);
  };
}
