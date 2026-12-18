# WatchPilot catalog: database schema (R1) for review

The tables live in [schema.sql](schema.sql). This page explains them and lists the decisions open for review.

- **Where the data lives today:** CSV files in git (`catalog/*.csv`, `catalog/checks/*.csv`) are the source of truth. `tools/catalog/load.mjs` builds a SQLite file from them on your machine (`catalog/build/catalog.sqlite`, not committed). Nothing is in the cloud.
- **Naming:** every table starts with `wp_` (WatchPilot). Our title ID is `wp_id`.
- **Scope:** this is the R1 regional layer only. The long-term layers for open data and the TMDB cache (`open_*`, `tmdb_*`) are in [the design doc](../docs/watchpilot-catalog-design.md), section 3, and aren't built.

```mermaid
erDiagram
    wp_title ||--o{ wp_external_id : "linked to TMDB by"
    wp_title ||--o{ wp_availability_observation : "seen on"
    wp_title ||--o{ wp_release : "released"
    wp_title ||--o{ wp_language_version : "audio in"
    wp_title ||--o{ wp_list : "picked in"
    wp_provider ||--o{ wp_availability_observation : "platform"
    wp_check_batch ||--o{ wp_availability_observation : "from file"

    wp_title {
        text wp_id PK "wpt_ + 16 chars"
        text kind "movie | series"
        text title "as on the platform"
        text original_language "ISO 639-1"
        text created_at
    }
    wp_external_id {
        text wp_id FK
        text scheme PK "tmdb_movie | tmdb_tv"
        text value PK
        text source "manual"
    }
    wp_provider {
        text provider_key PK "netflix, jiohotstar..."
        text display_name
        text aliases "JSON"
        text homepage_url
        text other_domains "JSON"
    }
    wp_check_batch {
        text batch_id PK "Friday date"
        text file_path
        text git_commit
        int rows
        int warnings
    }
    wp_availability_observation {
        text wp_id PK
        int season PK "0 = film or not recorded"
        text region PK
        text provider_key PK
        text monetization PK "'' = not recorded"
        text available_from PK "'' = not recorded"
        text first_seen_at
        text last_seen_at
        text gone_at "unused in R1"
        text observed_via "platform_page | manual"
        text evidence_url
        text checked_by
        text batch_id FK
    }
    wp_release {
        text wp_id PK
        int season PK
        text region PK
        text subregion PK
        text release_type PK "ott | theatrical"
        text language PK
        text provider_key PK
        text release_date
        text evidence_url
        text author
    }
    wp_language_version {
        text wp_id PK
        int season PK
        text language PK
        text kind PK "original | dub | subtitles"
        text region PK
        text provider_key PK
        text source "platform_page | channel_post"
        text evidence_url
        text author
    }
    wp_list {
        text list_id PK "friday-YYYY-MM-DD"
        text wp_id PK
        int season PK
        int position
        text note
        text author
    }
```

## Tables

| Table | One row is | Comes from |
|---|---|---|
| `wp_title` | A film or series we know about, with our own ID | `titles.csv` (the loader adds new titles with `--assign-ids`) |
| `wp_external_id` | A link from our ID to a TMDB ID. The only TMDB data stored | The `tmdb_kind`/`tmdb_id` columns of a check |
| `wp_provider` | A streaming platform | `providers.csv` |
| `wp_check_batch` | One Friday's check file | The file itself, plus the git commit that last changed it |
| `wp_availability_observation` | "We saw title X on platform Y in region Z", with the first and last time we saw it | Every check row |
| `wp_release` | The date a platform page gives for a title's release there | Check rows that have a page date. The later check wins if the date moved |
| `wp_language_version` | One audio language for a title on a platform, and whether it's the original or a dub | `audio_languages` of a check, with where it was read (page or post) |
| `wp_list` | A title in one of our curated lists, in order | Check rows with `pick = yes` |

Every fact row carries **evidence** (`evidence_url`), **who** (`checked_by` / `author`) and **when** (`created_at`, or first and last seen).

## Decisions for your review

1. **Blanks are stored as `''`, not NULL,** in key columns: season, monetization, page date and subregion. SQLite treats NULLs in a primary key as all different, so `''` keeps one row per fact. `season = 0` means "film, or season not recorded", and `kind` tells them apart. *Alternative:* a separate `season_recorded` flag.
2. **Title identity:** a check row matches an existing title by TMDB ID first, otherwise by kind + language + normalized title. Two spellings of the same title without a TMDB ID would become two titles until merged by hand. *Alternative:* always require a TMDB ID, which isn't possible for titles TMDB lacks.
3. **Release date slips:** `wp_release` keeps only the latest date per title, platform and region. The history stays in `wp_availability_observation`, because `available_from` is part of its key. *Alternative:* keep every date in `wp_release` with a `superseded_at` column.
4. **Series granularity is per season,** not per episode. Episodes stay with TMDB for now.
5. **Region and subregion:** everything is `IN` today. `subregion` (for example a state) exists but isn't filled.
6. **No corrections table yet:** `wp_override` from the design doc (fixing a TMDB field) isn't built in R1. Today a correction is a new check row.
7. **SQLite now, the same SQL later:** the column types are plain text and integer, so the schema moves to Cloudflare D1 (SQLite) unchanged, or to Postgres with small type changes.
