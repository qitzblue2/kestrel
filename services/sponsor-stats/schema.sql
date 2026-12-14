-- Daily counts per sponsor. Nothing here can tell players apart.
CREATE TABLE IF NOT EXISTS counts (
  day TEXT NOT NULL,          -- YYYY-MM-DD (UTC)
  sponsor TEXT NOT NULL,      -- the sponsor's id from content.json
  event TEXT NOT NULL,        -- view, click or join
  place TEXT NOT NULL,        -- home, sets, servers, start
  n INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (day, sponsor, event, place)
);

-- One-way daily keys so a single player can't inflate the numbers.
-- A key is a hash of (address, browser, day, secret salt): it can't be turned back into an address,
-- it changes every day, and rows older than two days are deleted by the daily clean-up.
CREATE TABLE IF NOT EXISTS seen (
  key TEXT PRIMARY KEY,
  day TEXT NOT NULL,
  n INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS seen_day ON seen (day);
