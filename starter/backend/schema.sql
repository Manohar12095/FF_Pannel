-- DRIP CLIENT license database (SQLite). All times: UTC epoch seconds.
-- Run PRAGMAs per connection from code: foreign_keys=ON, journal_mode=WAL, busy_timeout=5000.

CREATE TABLE IF NOT EXISTS schema_meta (
  version INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS admins (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  username      TEXT    NOT NULL UNIQUE COLLATE NOCASE,
  password_hash TEXT    NOT NULL,            -- scrypt$N$r$p$saltB64$hashB64
  failed_logins INTEGER NOT NULL DEFAULT 0,
  locked_until  INTEGER,
  last_login_at INTEGER,
  created_at    INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  display_name TEXT    NOT NULL,
  contact      TEXT,
  notes        TEXT,
  created_at   INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS license_keys (
  id                 INTEGER PRIMARY KEY AUTOINCREMENT,
  key_hash           TEXT    NOT NULL UNIQUE,   -- HMAC-SHA256(KEY_PEPPER, normalized key), hex
  key_prefix         TEXT    NOT NULL,          -- e.g. DRIP-AB12 (display only)
  user_id            INTEGER REFERENCES users(id)  ON DELETE SET NULL,
  enabled            INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1)),
  max_devices        INTEGER NOT NULL DEFAULT 1 CHECK (max_devices BETWEEN 1 AND 5),
  duration_days      INTEGER CHECK (duration_days IS NULL OR duration_days > 0),
  expires_at         INTEGER,                   -- NULL = never; set at first activation if duration_days is used
  first_activated_at INTEGER,
  note               TEXT,
  created_by         INTEGER REFERENCES admins(id) ON DELETE SET NULL,
  created_at         INTEGER NOT NULL,
  updated_at         INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_keys_user    ON license_keys(user_id);
CREATE INDEX IF NOT EXISTS idx_keys_expires ON license_keys(expires_at);
CREATE INDEX IF NOT EXISTS idx_keys_prefix  ON license_keys(key_prefix);

CREATE TABLE IF NOT EXISTS device_bindings (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  key_id        INTEGER NOT NULL REFERENCES license_keys(id) ON DELETE CASCADE,
  device_hash   TEXT    NOT NULL,               -- HMAC-SHA256(KEY_PEPPER, deviceId), hex
  device_label  TEXT,
  first_seen_at INTEGER NOT NULL,
  last_seen_at  INTEGER NOT NULL,
  UNIQUE (key_id, device_hash)
);
CREATE INDEX IF NOT EXISTS idx_bindings_key ON device_bindings(key_id);

CREATE TABLE IF NOT EXISTS audit_log (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  admin_id    INTEGER REFERENCES admins(id) ON DELETE SET NULL,
  action      TEXT    NOT NULL,                 -- e.g. key.create, key.disable, device.reset
  target_type TEXT,
  target_id   INTEGER,
  detail      TEXT,                             -- JSON, never contains secrets
  ip          TEXT,
  created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_log(created_at DESC);

INSERT INTO schema_meta (version) SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM schema_meta);
