# BACKEND — license keys, admin dashboard, API

Location: `backend/`. Node 20+ LTS, TypeScript (strict), Express, better-sqlite3, zod, jose, helmet, express-rate-limit, vitest + supertest.
Port 8787 (env `PORT`). Everything under `/api/v1`. Admin dashboard (static) at `/admin`.

## 1. Environment (`backend/.env.example` is provided)

`PORT`, `DATABASE_PATH` (default `./data/drip.db`), `KEY_PEPPER` (≥ 32 random bytes, base64), `ADMIN_JWT_SECRET` (≥ 32 random bytes, base64),
`RECEIPT_PRIVATE_KEY_PATH` (PKCS#8 PEM, P-256), `COOKIE_SECURE` (`true` in production), `TRUST_PROXY` (`1` behind a reverse proxy), `APP_MIN_VERSION_CODE`, `APP_LATEST_VERSION_CODE`, `MAINTENANCE` (`false`).
The server **refuses to start** if a secret is missing or too short.

Generate receipt keys:
```bash
openssl ecparam -name prime256v1 -genkey -noout | openssl pkcs8 -topk8 -nocrypt -out receipt-private.pem
openssl ec -in receipt-private.pem -pubout -out receipt-public.pem   # embed this public key in the Android app
```

## 2. Database

Schema: `starter/backend/schema.sql` → move to `backend/src/db/schema.sql`. All times are **UTC epoch seconds** (INTEGER).
Tables: `admins`, `users`, `license_keys`, `device_bindings`, `audit_log`, `schema_meta`. Run migrations on start inside a transaction.
Use `PRAGMA foreign_keys=ON`, WAL, `busy_timeout=5000`. File mode `600`. All SQL parameterized. A `Repository` interface hides SQLite.

**Key format:** `DRIP-XXXX-XXXX-XXXX-XXXX`, 16 chars from Crockford base32 (`0123456789ABCDEFGHJKMNPQRSTVWXYZ`) via `crypto.randomInt`/`randomBytes` (80 bits).
**Stored:** `key_hash = HMAC-SHA256(KEY_PEPPER, normalizedKey)` hex, plus `key_prefix` (`DRIP-ABCD`) for display. The full key is shown to the admin **once**, at creation.
**Device:** `device_hash = HMAC-SHA256(KEY_PEPPER, deviceId)`.

**Status (derived, never stored):** `DISABLED` if `enabled=0`; else `EXPIRED` if `expires_at` ≤ now; else `UNUSED` if no device bindings ever (`first_activated_at IS NULL`); else `ACTIVE`.
**Expiry:** admin sets either an absolute `expiresAt` or `durationDays`. With `durationDays`, `expires_at` is computed at **first activation** (`now + days*86400`). Neither = no expiry.

## 3. Rules

- Activation is a **single transaction** (`BEGIN IMMEDIATE`): load key → check enabled/expiry → check binding for this device → if new device and bindings ≥ `max_devices` → `DEVICE_LIMIT` → insert binding → set `first_activated_at`/`expires_at` if first.
- Validation never creates a binding (`DEVICE_NOT_BOUND` if missing). Both update `last_seen_at`.
- Binding to users: admin links a key to a `users` row (name/contact/notes). Optional per key: none. Admin can reset all devices or remove one device.
- Unknown key, wrong format, and hash mismatch all return the same `KEY_INVALID` after similar work (no key enumeration).
- Time comes from an injectable `Clock` (tests control it).

## 4. Public API (mobile app)

All bodies JSON, all responses `Content-Type: application/json`. Errors: `{ "error": { "code": "...", "message": "..." } }`.

| Method & path | Request | Success | Error codes |
|---|---|---|---|
| `GET /health` | — | `{ "ok": true }` | — |
| `GET /app/config` | — | `{ "minSupportedVersionCode": 1, "latestVersionCode": 1, "maintenance": false, "message": null }` | — |
| `POST /license/activate` | `{ "key", "deviceId" (uuid), "deviceLabel"? (≤40), "appVersionCode" }` | `LicenseResponse` | `VALIDATION` 400, `KEY_INVALID` 404, `KEY_DISABLED` 403, `KEY_EXPIRED` 403, `DEVICE_LIMIT` 403, `RATE_LIMITED` 429 |
| `POST /license/validate` | same | `LicenseResponse` | as above + `DEVICE_NOT_BOUND` 403 |
| `POST /license/deactivate` | `{ "key", "deviceId" }` | `{ "ok": true }` | `KEY_INVALID`, `DEVICE_NOT_BOUND` |

`LicenseResponse`:
```json
{
  "status": "ACTIVE",
  "keyPrefix": "DRIP-AB12",
  "user": { "displayName": "Alex" },
  "expiresAt": 1798761600,
  "serverTime": 1767225600,
  "devices": { "used": 1, "max": 1 },
  "receipt": "<base64url(payloadJson)>.<base64url(ES256 DER signature)>"
}
```
Receipt payload JSON: `{ "keyPrefix", "deviceHash", "expiresAt", "serverTime", "status" }`. The app verifies the signature with the embedded public key and checks `deviceHash`.
Rate limits: 20 requests / 10 min / IP on license routes; 5 failed activations / 15 min / (IP + key-hash) → 429.

## 5. Admin API (cookie session) and dashboard

Auth: `POST /admin/login` `{username,password}` → sets cookie `drip_admin` (`HttpOnly; Secure (prod); SameSite=Strict; Path=/api/v1/admin; Max-Age=8h`),
JWT HS256 via `jose`. Passwords hashed with built-in `crypto.scrypt` (N=32768, r=8, p=1, 16-byte salt, `maxmem` raised) stored as `scrypt$N$r$p$salt$hash`; compare with `timingSafeEqual`.
Lockout: 5 failures → 15 min lock (per account) + IP rate limit 10/15 min. Mutating routes require `Content-Type: application/json` and header `X-Requested-With: drip-admin` (CSRF defence on top of SameSite).
First admin: `npm run admin:create` (prompts for username/password; min 12 chars). No default credentials, ever.

| Method & path | Purpose |
|---|---|
| `POST /admin/login`, `POST /admin/logout`, `GET /admin/me` | Session |
| `GET /admin/stats` | Counts by status, activations last 7 days |
| `GET /admin/users?q=` · `POST /admin/users` · `PATCH /admin/users/:id` | Authorized users (`displayName`, `contact`, `notes`) |
| `GET /admin/keys?status=&q=&userId=&page=&pageSize=` | List (never returns full key) |
| `POST /admin/keys` `{count 1–100, userId?, expiresAt? \| durationDays?, maxDevices 1–5 (default 1), note?}` | **Generate** → returns `[{id, key, keyPrefix}]` plaintext once |
| `GET /admin/keys/:id` | Detail with devices and status |
| `PATCH /admin/keys/:id` `{enabled?, expiresAt?, durationDays?, maxDevices?, userId?, note?}` | **Activate/deactivate** (`enabled`), set expiry, bind to user |
| `DELETE /admin/keys/:id/devices/:bindingId` · `POST /admin/keys/:id/devices/reset` | Unbind devices |
| `GET /admin/audit?page=` | Audit log (who did what, IP) |

Every mutating admin action writes `audit_log` (`action`, `target_type`, `target_id`, JSON `detail` without secrets, `ip`).

**Dashboard (`backend/admin-ui`, no build step):** login screen; tabs Keys / Users / Audit; Keys table with status badges (ACTIVE green, UNUSED violet, EXPIRED amber, DISABLED red),
filters (status, user, search prefix), "Generate keys" dialog (count, user, expiry or duration, max devices, note) → result dialog with **Copy all** (shown once),
row actions: enable/disable, extend/set expiry, assign user, view/reset devices. Responsive (usable on a phone), same black/neon theme, no external CDN (CSP `default-src 'self'`).

## 6. Security checklist (all required)

- HTTPS only in production (terminate TLS at a reverse proxy; set `TRUST_PROXY`). HSTS via helmet.
- helmet defaults + strict CSP for the dashboard; no inline scripts; `Cache-Control: no-store` on API responses.
- zod validation on every body/query; reject unknown fields; request body limit 10 kB.
- Rate limiting as above; constant-time hash comparisons; generic errors for auth and key failures.
- Never log keys, passwords, cookies, receipts; redact `Authorization`/cookie headers.
- DB file permissions 600, outside the web root; nightly backup with SQLite `VACUUM INTO` to an encrypted location; document restore.
- SQLite is not encrypted at rest by itself: run on an encrypted volume (cloud disk encryption) or switch the repository to managed Postgres. Document the choice in `docs/DECISIONS.md`.
- Dependencies pinned via lockfile; `npm audit` clean for high/critical before release.
- Admin cookie flags as above; session invalidated on password change.

## 7. Required tests (vitest)

Key generation format and uniqueness; hash determinism; status derivation across boundaries (expires exactly now); activation happy path;
duration-based expiry set once; device limit race (two concurrent activations, 1 slot → exactly one wins); disabled/expired rejection;
validation without binding; receipt signature verifies with public key and fails when payload changes; rate limit; admin login lockout;
admin routes reject missing cookie/CSRF header; audit rows written; zod rejects bad input.

## 8. Scripts (`package.json`)

`dev` (tsx watch), `build` (tsc), `start` (node dist), `typecheck` (tsc --noEmit), `test` (vitest run), `admin:create`, `db:backup`.
