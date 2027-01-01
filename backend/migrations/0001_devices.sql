-- Only what the push experiment needs. Accounts, scores and contests arrive in Phase 4.
CREATE TABLE device (
  token TEXT PRIMARY KEY,
  uid TEXT NOT NULL,
  updated_at INTEGER NOT NULL
) WITHOUT ROWID;
CREATE INDEX device_uid ON device (uid, updated_at);

-- One row per person, so a limit costs one write.
CREATE TABLE push_limit (
  uid TEXT PRIMARY KEY,
  sent_at INTEGER NOT NULL
) WITHOUT ROWID;
