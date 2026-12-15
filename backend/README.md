# DRIP CLIENT licence backend

Node 20+ (verified on Node 26) / TypeScript / Express 4 / `node:sqlite` + static admin dashboard.

## Setup

```bash
cd backend
npm install
cp .env.example .env          # then set KEY_PEPPER and ADMIN_JWT_SECRET (32+ random bytes, base64)
npm run admin:create          # prints the first admin password once
npm run dev                   # http://localhost:4000  (dashboard: /admin)
```

Generate the receipt key pair once (server private key, Android public key):

```bash
node -e "const c=require('crypto'),fs=require('fs');const {privateKey,publicKey}=c.generateKeyPairSync('ec',{namedCurve:'P-256'});fs.writeFileSync('keys/receipt-private.pem',privateKey.export({type:'pkcs8',format:'pem'}));fs.writeFileSync('../android/app/src/main/assets/receipt_public.pem',publicKey.export({type:'spki',format:'pem'}))"
```

## Scripts

| Command | Purpose |
|---|---|
| `npm run dev` | Watch mode server |
| `npm run typecheck` | `tsc --noEmit` |
| `npm test` | Vitest + Supertest |
| `npm run build` | Compile to `dist/` and copy the admin UI |
| `npm start` | Run the built server |
| `npm run admin:create` | Create an admin account |
| `npm run db:backup` | Copy the SQLite file with a timestamp |

## Security

- Helmet, JSON body limit, rate limiting on public and admin routes.
- Passwords hashed with `scrypt`; sessions are `HttpOnly` cookies signed `jose` JWTs; CSRF token required on every
  admin mutation, including login.
- Parameterised SQL only, UTC epoch seconds, no key/password/token logging.
- `MAINTENANCE=true` answers 503 for activate/validate.

## Smoke test

Two implementations of the same flow (create admin → login → generate key → activate → validate → disable →
validate fails):

```bash
ADMIN_USER=you ADMIN_PASS=... bash scripts/smoke.sh http://localhost:4000   # curl + jq
ADMIN_USER=you ADMIN_PASS=... node scripts/smoke.mjs  http://localhost:4000   # plain Node, Windows/CI
```

Both expect an existing admin (`npm run admin:create`). For automation,
`ADMIN_USERNAME=... ADMIN_PASSWORD=... node scripts/adminCreateEnv.mjs` creates one without prompts.
