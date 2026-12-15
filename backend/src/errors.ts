/** One error type for every API failure. Codes match docs/BACKEND_API.md section 4. */
export type ErrorCode =
  | 'VALIDATION'
  | 'KEY_INVALID'
  | 'KEY_DISABLED'
  | 'KEY_EXPIRED'
  | 'DEVICE_LIMIT'
  | 'DEVICE_NOT_BOUND'
  | 'RATE_LIMITED'
  | 'UNAUTHORIZED'
  | 'FORBIDDEN'
  | 'NOT_FOUND'
  | 'MAINTENANCE'
  | 'INTERNAL';

const STATUS: Record<ErrorCode, number> = {
  VALIDATION: 400,
  KEY_INVALID: 404,
  KEY_DISABLED: 403,
  KEY_EXPIRED: 403,
  DEVICE_LIMIT: 403,
  DEVICE_NOT_BOUND: 403,
  RATE_LIMITED: 429,
  UNAUTHORIZED: 401,
  FORBIDDEN: 403,
  NOT_FOUND: 404,
  MAINTENANCE: 503,
  INTERNAL: 500,
};

const MESSAGE: Record<ErrorCode, string> = {
  VALIDATION: 'The request is invalid.',
  KEY_INVALID: 'This license key is not valid.',
  KEY_DISABLED: 'This license key has been disabled.',
  KEY_EXPIRED: 'This license key has expired.',
  DEVICE_LIMIT: 'This license key is already active on the maximum number of devices.',
  DEVICE_NOT_BOUND: 'This device is not activated for this license key.',
  RATE_LIMITED: 'Too many requests. Try again later.',
  UNAUTHORIZED: 'Authentication required.',
  FORBIDDEN: 'Not allowed.',
  NOT_FOUND: 'Not found.',
  MAINTENANCE: 'The server is under maintenance.',
  INTERNAL: 'Something went wrong.',
};

export class AppError extends Error {
  readonly code: ErrorCode;
  readonly status: number;
  readonly expose: boolean;

  constructor(code: ErrorCode, message?: string, expose = true) {
    super(message ?? MESSAGE[code]);
    this.code = code;
    this.status = STATUS[code];
    this.expose = expose;
  }
}

export function errorBody(code: ErrorCode, message: string): { error: { code: ErrorCode; message: string } } {
  return { error: { code, message } };
}
