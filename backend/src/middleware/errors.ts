import type { NextFunction, Request, Response } from 'express';
import { AppError, errorBody } from '../errors.js';

/** 404 for unknown API paths, always JSON. */
export function notFoundHandler(_req: Request, res: Response): void {
  res.status(404).json(errorBody('NOT_FOUND', 'Not found.'));
}

/** Single error funnel: never leaks stack traces or SQL text to the client. */
export function errorHandler(
  error: unknown,
  _req: Request,
  res: Response,
  next: NextFunction,
): void {
  if (res.headersSent) {
    next(error);
    return;
  }
  if (error instanceof AppError) {
    res.status(error.status).json(errorBody(error.code, error.message));
    return;
  }
  const message = error instanceof Error ? error.message : 'Unknown error';
  // Log without request bodies: they may contain license keys.
  console.error(`[error] ${message}`);
  res.status(500).json(errorBody('INTERNAL', 'Something went wrong.'));
}
