-- WatchPilot own catalog, phase R1 (regional layer). SQLite.
-- Built from catalog/*.csv by tools/catalog/load.mjs. The database is rebuilt from the
-- files on every run, so the CSV files in git are the source of truth.
-- Design: docs/own-catalog-design.md, sections 3.2 and 9. Nothing here is TMDB data:
-- TMDB appears only as an ID in own_external_id.

PRAGMA foreign_keys = ON;

CREATE TABLE own_provider (
  provider_key  TEXT PRIMARY KEY,           -- our canonical key, e.g. 'jiohotstar'
  display_name  TEXT NOT NULL,
  aliases       TEXT NOT NULL DEFAULT '[]', -- JSON array of other names seen on pages
  homepage_url  TEXT NOT NULL,
  other_domains TEXT NOT NULL DEFAULT '[]'  -- JSON array of other sites the platform's pages live on
);

CREATE TABLE own_title (
  wp_id              TEXT PRIMARY KEY,      -- 'wpt_' + 16 base32 chars, from catalog/titles.csv
  kind               TEXT NOT NULL CHECK (kind IN ('movie','series')),
  title              TEXT NOT NULL,         -- as shown on the platform when first registered
  original_language  TEXT NOT NULL,
  created_at         TEXT NOT NULL
);

CREATE TABLE own_external_id (
  wp_id   TEXT NOT NULL REFERENCES own_title(wp_id),
  scheme  TEXT NOT NULL,                    -- 'tmdb_movie' | 'tmdb_tv'
  value   TEXT NOT NULL,
  source  TEXT NOT NULL,                    -- where the mapping came from ('manual')
  PRIMARY KEY (scheme, value)
);

CREATE TABLE own_check_batch (
  batch_id    TEXT PRIMARY KEY,             -- the file's date, e.g. '2026-12-18'
  file_path   TEXT NOT NULL,
  git_commit  TEXT,                         -- last commit that touched the file, if any
  rows        INTEGER NOT NULL,
  warnings    INTEGER NOT NULL
);

-- What we saw on a platform's own page. first_seen_at / last_seen_at are the earliest and
-- latest check of the same title + season + platform + region + monetization + date.
CREATE TABLE own_availability_observation (
  wp_id           TEXT NOT NULL REFERENCES own_title(wp_id),
  season          INTEGER NOT NULL DEFAULT 0,   -- 0 for films, or a series whose season wasn't recorded
  region          TEXT NOT NULL,
  provider_key    TEXT NOT NULL REFERENCES own_provider(provider_key),
  monetization    TEXT NOT NULL CHECK (monetization IN ('flatrate','free','ads','rent','buy','')),  -- '' = not recorded
  available_from  TEXT NOT NULL DEFAULT '',     -- the date the platform page shows; '' = not recorded
  first_seen_at   TEXT NOT NULL,
  last_seen_at    TEXT NOT NULL,
  gone_at         TEXT,                         -- not used in R1 (needs repeat checks)
  observed_via    TEXT NOT NULL CHECK (observed_via IN ('platform_page','manual')),
  evidence_url    TEXT NOT NULL,
  checked_by      TEXT NOT NULL,
  batch_id        TEXT NOT NULL REFERENCES own_check_batch(batch_id),
  PRIMARY KEY (wp_id, season, region, provider_key, monetization, available_from)
);

CREATE TABLE own_release (
  wp_id         TEXT NOT NULL REFERENCES own_title(wp_id),
  season        INTEGER NOT NULL DEFAULT 0,
  region        TEXT NOT NULL,
  subregion     TEXT NOT NULL DEFAULT '',       -- '' = whole country
  release_type  TEXT NOT NULL CHECK (release_type IN ('ott','theatrical')),
  release_date  TEXT NOT NULL,
  language      TEXT NOT NULL DEFAULT '',       -- '' = original version
  provider_key  TEXT NOT NULL DEFAULT '',       -- for OTT releases
  evidence_url  TEXT NOT NULL,
  author        TEXT NOT NULL,
  created_at    TEXT NOT NULL,
  PRIMARY KEY (wp_id, season, region, subregion, release_type, language, provider_key)
);

CREATE TABLE own_language_version (
  wp_id         TEXT NOT NULL REFERENCES own_title(wp_id),
  season        INTEGER NOT NULL DEFAULT 0,
  language      TEXT NOT NULL,
  kind          TEXT NOT NULL CHECK (kind IN ('original','dub','subtitles')),
  region        TEXT NOT NULL DEFAULT '',
  provider_key  TEXT NOT NULL DEFAULT '',
  source        TEXT NOT NULL CHECK (source IN ('platform_page','channel_post')),  -- where the language was read
  evidence_url  TEXT NOT NULL,
  author        TEXT NOT NULL,
  created_at    TEXT NOT NULL,
  PRIMARY KEY (wp_id, season, language, kind, region, provider_key)
);

CREATE TABLE own_list (
  list_id     TEXT NOT NULL,                  -- 'friday-2026-12-18'
  wp_id       TEXT NOT NULL REFERENCES own_title(wp_id),
  season      INTEGER NOT NULL DEFAULT 0,
  position    INTEGER NOT NULL,
  note        TEXT,
  author      TEXT NOT NULL,
  created_at  TEXT NOT NULL,
  PRIMARY KEY (list_id, wp_id, season)
);
