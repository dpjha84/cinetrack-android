# WatchPilot catalog (phase R1)

The regional layer of WatchPilot's WatchPilot catalog. Its data is what **we** checked on the streaming platforms' own pages, starting with the Friday "New on OTT this weekend" checks for the WhatsApp channel. TMDB appears only as an ID. No TMDB titles, posters or cast are stored here.

Design and reasons: [docs/watchpilot-catalog-design.md](../docs/watchpilot-catalog-design.md), section 9.

| File | What | Who edits |
|---|---|---|
| `checks/YYYY-MM-DD.csv` | One file per Friday: every title checked that week | Whoever did the checks |
| `titles.csv` | Our title registry: `wp_id` ↔ title, language and optional TMDB ID | The loader (`--assign-ids`); fix by hand only to merge duplicates |
| `providers.csv` | Our platform keys, names, home pages and other sites their pages live on | By hand, when a new platform appears |
| `schema.sql` | SQLite tables | With the design doc |
| `build/catalog.sqlite` | Built from the files above; not in git | The loader |

## Columns of a checks file

| Column | Required | Example | Rule |
|---|---|---|---|
| `checked_at` | yes | `2026-12-18T15:40+05:30` | When you looked at the page, with the time zone. A date alone is accepted, with a warning |
| `checked_by` | yes | `wp-marketing` | Who checked |
| `title` | yes | as on the platform | |
| `kind` | yes | `movie` / `series` | |
| `season` | series | `2` | Blank for films. For a series, blank means not recorded (warning) |
| `tmdb_kind`, `tmdb_id` | no | `movie`, `123456` | Both or neither. `tv` for series. The only link to TMDB |
| `original_language` | yes | `ta` | ISO 639-1 |
| `platform` | yes | `jiohotstar` | A key from `providers.csv` |
| `region` | yes | `IN` | |
| `release_type` | yes | `ott` | `ott` or `theatrical` |
| `available_from` | should | `2026-12-19` | The date the platform page shows. Blank means not recorded (warning), and no release date is stored |
| `audio_languages` | no | `"ta,te,hi"` | Audio languages, including the original. Quote it, because it contains commas |
| `audio_source` | with audio | `page` | `page` = read on the platform page; `post` = only from our channel post (warning) |
| `monetization` | should | `flatrate` | `flatrate`, `free`, `ads`, `rent` or `buy`. Blank means not recorded (warning) |
| `evidence_url` | yes | the platform's title page | `https://` on the platform's own site |
| `pick` | no | `yes` | In that Friday's curated list. The order in the file is the list order |
| `note` | no | `All 8 episodes` | Our own words |

**Only facts read on the platform's page.** Leave a field blank rather than guess, the same rule as the WhatsApp post. Genre and cast aren't recorded here, because the app gets them from TMDB.

## Run it

Needs Node 22.13 or later (it uses the built-in `node:sqlite`). No npm install.

```
node tools/catalog/load.mjs --check-only    # validate only
node tools/catalog/load.mjs --assign-ids    # register new titles in titles.csv, then build the db
node tools/catalog/load.mjs                 # build the db (fails if a title isn't registered)
node --test tools/catalog/load.test.mjs     # tests
```

- **Errors** stop the run, and nothing is written.
- **Warnings** point at things to look at again: evidence on a non-platform site, a date far from the check, or a release date that changed between two Fridays. When a date changes, the later check wins in `wp_release`, and both stay in `wp_availability_observation`.
- The database is rebuilt from the files every time, so running it twice gives the same tables.
