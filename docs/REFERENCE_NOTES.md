# REFERENCE NOTES

Short notes for the human maintainer. Nothing here is shipped.

## License flow (happy path)

1. Backend: `npm install`, copy `.env.example` to `.env`, set `KEY_PEPPER` and `ADMIN_JWT_SECRET` (32+ random bytes,
   base64), keep `RECEIPT_PRIVATE_KEY_PATH=./keys/receipt-private.pem`.
2. `npm run admin:create` → creates the first admin, prints the password **once**.
3. Start: `npm run dev`; admin dashboard at `http://localhost:4000/admin`.
4. Create a license key in the dashboard, copy `DRIP-XXXX-XXXX-XXXX-XXXX`.
5. Android: activation screen → paste key → activate. Only the key, the hashed device id and the app version are sent.
6. Validation repeats every 12 h; offline works for 72 h; a disabled/expired key blocks the overlay immediately.

## Receipt keys

- `backend/keys/receipt-private.pem` — ES256 (P-256) PKCS#8, server only, never commit to a public repo.
- `android/app/src/main/assets/receipt_public.pem` — the matching SPKI public key, verified with
  `SHA256withECDSA` in `ReceiptVerifier`.
- Rotating the pair invalidates old receipts; clients re-activate against the server, which is why the receipt is not
  the source of truth.

## Local data

- DataStore: `files/datastore/drip_settings.preferences_pb` (all settings, profile, license snapshot).
- Room: `databases/drip.db` (custom presets, matches, training sessions, lesson progress).
- Keystore: AES/GCM key protecting the license key and receipt ciphertext stored in DataStore.

## What the backend never sees

Free Fire UID, nickname, region, play style, match log, training scores, guide progress, crosshair settings. Only
license key, hashed device id, device label, app version code.
