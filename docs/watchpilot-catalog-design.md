# WatchPilot catalog: data store and TMDB ingest pipeline (design)

Status: **design only, for review.** Nothing in this document has been built, deployed or paid for.
No API keys, cloud resources or accounts have been created. Every step marked *needs approval* waits for the user's go-ahead.

**Current build plan: section 9 (regional layer first, added 2026-12-18).** Sections 3–6 describe the long-term target; section 7 is the original order, superseded by section 9 for now.

Date: 2026-12-15. Based on `origin/main` at 5.7.0 (1025), commit `0a53b4b`.

---

## 0. Read this first: what the terms allow

The plan as briefed is to "pull data from TMDB and feed it back to our WatchPilot data store", then later serve the app from that store without TMDB. **TMDB's API terms do not allow that under the standard licence.** JustWatch data is tied to TMDB in the same way. The design below is therefore built to stay inside the terms, and section 0.4 lists the two ways to remove the conflict.

This is a reading of the published terms, not legal advice.

### 0.1 Sources read (2026-12-15)

| Document | URL | Version |
|---|---|---|
| TMDB API Terms of Use ("API ToU") | https://www.themoviedb.org/api-terms-of-use | "last updated on: October 20, 2023" |
| TMDB website Terms of Use ("Site ToU") | https://www.themoviedb.org/terms-of-use | "last updated on: May 10, 2024" |
| TMDB developer FAQ | https://developer.themoviedb.org/docs/faq | no date in the text |
| TMDB rate limiting | https://developer.themoviedb.org/docs/rate-limiting | no date in the text |
| TMDB watch-providers reference (movie / TV) | https://developer.themoviedb.org/reference/movie-watch-providers, https://developer.themoviedb.org/reference/tv-series-watch-providers | page updated 2025-10-01 |
| JustWatch streaming API page | https://www.justwatch.com/us/JustWatch-Streaming-API | footer © 2026 |
| JustWatch partner docs (API, data export, content partner, widget T&C) | https://apis.justwatch.com/docs | — |
| JustWatch terms of use | https://www.justwatch.com/us/terms-of-use | **404 at the time of reading; not reviewed** |

The quotes below are kept short. The full clauses are at the URLs.

### 0.2 TMDB: what the terms say

| Topic | Clause | What it means for this project |
|---|---|---|
| **Caching limit** | API ToU 1.C, Restrictions. You may not "Cache, for longer than 6 months, any information obtained through or from TMDB or the TMDB APIs." | Any TMDB-sourced record in our store must expire and be removed or re-fetched within 6 months. A permanent TMDB-fed database is not allowed. |
| **Derivatives** | API ToU 1.C. You may not "Make derivatives of the TMDB APIs or TMDB Content." 1.A: TMDB "reserves all rights not expressly granted herein, including the right to make derivatives". | A dataset built by copying and reshaping TMDB records is very likely a derivative. Our own corrections must not be a modified copy of TMDB data that outlives the cache. |
| **No sublicensing or resale** | API ToU 1.A: licence is "non-exclusive, non-transferable, non-sublicensable". 1.C: may not "Sell, lease, or sublicense ... TMDB Content". | Our store may serve **our own app** only. No partner feeds or public API built on TMDB data. |
| **On termination: purge everything** | API ToU 1.D: you "must promptly delete or otherwise purge all TMDB Content, including any cached content." 1.D also says "TMDB may terminate the license at any time for any reason." | If the licence ends, every TMDB-derived row must be deletable on short notice. So the store must always know which rows came from TMDB. |
| **Commercial use** | API ToU 2.A: the licence "does not permit any commercial use". Commercial use "is only permitted under a separate written agreement" and "may be subject to ... payment of fees." 2.A lists revenue "from advertising" among its examples of commercial use. FAQ: a project is commercial "if the primary purpose is to create revenue". | See 0.4. The app links `play-services-ads`. It shows a sponsored banner (`ui/components/SponsoredBannerCard.kt`) and trailer interstitial ads (`util/TrailerInterstitialAdManager.kt`), and has Play Billing code. TMDB decides whether use is commercial "in its sole discretion". **This is a question for today's app, not only for this project.** |
| **Datasets / ML** | API ToU 1.C bans use "for training, a machine learning (ML)" system. 2.A lists "collecting data sets containing TMDB Content" for such training as commercial. | Do not use the store to train or tune any ML or recommendation model without TMDB's written OK. |
| **Website scraping** | Site ToU 3.B: must not "copy, download, reproduce, duplicate, archive, scrape" site Materials. Must not "build a business ... utilizing" them unless authorized. | The pipeline uses the API only, never the website. |
| **Attribution** | API ToU 3: "You must use the TMDB logo" (less prominent than our own marks). Required notice: "This [...] uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB." The FAQ wants it in an "About" or "Credits" section. | Already in the app (Profile → About & legal). It stays for as long as any TMDB data is shown, including data served from our store. |
| **Rate limits** | Rate-limiting page: the old limits are disabled, but upper limits "sit somewhere in the 40 requests per second range"; "respect the `429`". API ToU 1.C: no "excessive amount of bandwidth". | The pipeline caps itself well below that limit (section 4.4). |
| **Ownership** | FAQ: "We do not claim ownership of any of the images or data in the API." API ToU 4: TMDB owns the APIs. | TMDB doesn't claim the facts, but **our access is governed by the contract**. Images belong to their rights holders, not TMDB. So we must not copy images into our own storage. |

### 0.3 JustWatch provider data via TMDB

| Topic | Source | What it means |
|---|---|---|
| **Attribution** | TMDB watch-providers reference, "JustWatch Attribution Required": "In order to use this data you must attribute the source of the data as **JustWatch**." Non-compliance: "we will revoke access to the API." | Every screen showing availability must keep the JustWatch credit, whether the data comes live from TMDB or from our store. |
| **Scope of the data** | Same page: it's "just enough information to display what's available where", with no full deep links. | It's a display feed, not a licensed dataset. |
| **Storage / redistribution** | No JustWatch clause found. The data comes through TMDB, so TMDB's 6-month cache limit and purge duty apply to it as "information obtained through ... the TMDB APIs". | Provider rows get the same TTL and purge handling as other TMDB rows. |
| **Independent use** | JustWatch API, data-export and content-partner docs: access is by contract, e.g. "Once the contract is concluded, each partner is handed a unique partner token." Contact: data-partner@justwatch.com. The JustWatch Partner Widget T&C (4.1) allow downloads "only ... for private, non-commercial use", but they cover the widget only. | **Serving provider availability without TMDB needs our own source:** a JustWatch partner contract or another licensed feed. The app already calls a Streaming Availability API through `server/streaming-proxy` for deep links. That service has its own terms, which this review did not cover. |
| **Gap** | JustWatch's general terms of use returned 404. | Re-check before relying on provider data beyond display. |

### 0.4 What this means for the plan

1. **Not allowed under the standard licence:** a permanent copy of TMDB (or JustWatch-via-TMDB) data that we keep correcting and later serve "without TMDB". That's caching beyond 6 months, a derivative, and data we'd have to purge if the licence ended.
2. **Allowed under the standard licence:**
   - A **rolling server-side cache** of TMDB data for our own app. Each record is re-fetched or deleted within 6 months, can be purged in one operation, and carries TMDB/JustWatch attribution when shown.
   - **Data that is genuinely ours**, kept permanently: our IDs, our corrections and additions entered from non-TMDB evidence, our observation log (e.g. "first seen on app"), editorial lists and user data.
   - **Openly licensed data** from other sources, such as Wikidata, kept under that licence (see 3.3).
3. **There are two ways to remove the conflict.** Both need the user's decision and an outward-facing step, so *needs approval*:
   - **A.** Ask TMDB for a written commercial agreement (sales@themoviedb.org) that covers the ads and allows long-term storage in our own store. This may cost money. It's worth asking either way, because the ads may already make the app "commercial" under 2.A.
   - **B.** Build the long-term store from non-TMDB sources (WatchPilot data and open data), with TMDB only as a rolling cache that can be switched off. **This design follows B, and stays compatible with A.** If A is signed, the TTL and purge rules in section 4 can be relaxed to whatever the agreement says.
4. Provider availability without TMDB needs a separate licence (JustWatch partner contract or another feed). Without one, "streaming availability" stays a TMDB-cached field.

### 0.5 Status (updated 2026-12-18)

- **Option A is under way.** On 18 Dec 2026 the user emailed TMDB sales asking for a commercial licence. No reply yet. A licence may come with different caching and storage terms. Until a signed agreement says otherwise, this design keeps the standard-licence rules: re-sync or delete every TMDB-derived record within 6 months, and be able to purge it all.
- **Data we can own long-term.** This is data we collect or create ourselves, linked to TMDB IDs only through the crosswalk (`wp_external_id`). It's the part that survives if TMDB is dropped or replaced:
  - **OTT availability we check ourselves** on the platforms' own pages, recorded as `wp_availability_observation` with `observed_via='platform_page'`. *Open point:* each platform's own terms may restrict automated checks. Start with manual checks, or a platform's official feed, and review those terms before automating.
  - **Indian regional release dates**, per state or market where they differ, with an evidence URL (section 3.2, `wp_release`).
  - **Dubbed-language versions**: which audio languages a title is released or streamed in, and where (`wp_language_version`).
  - **Our picks and notes**: curated lists, short descriptions, tags (`wp_text`, `wp_list`).
  - **User signals**: tracking, ratings and watch progress the app already holds in Firestore, aggregated without personal data.
- **Kept apart by design:** TMDB-derived fields live only in `tmdb_*` tables. Each of those rows has `fetched_at` and `expires_at`, and a refresh job (section 4.3). Nothing in `wp_*` copies a TMDB value. So TMDB can be dropped or replaced later without touching our WatchPilot data.

---

## 1. How the app uses TMDB today (the minimum schema)

### 1.1 Endpoints (`data/remote/tmdb/TmdbApiService.kt`)

| Area | Endpoints | Used for |
|---|---|---|
| Lists | `trending/all/day`, `trending/all/week`, `movie/now_playing`, `movie/upcoming`, `movie/popular`, `movie/top_rated`, `tv/popular`, `tv/top_rated`, `tv/on_the_air`, `tv/airing_today`, `person/popular` | Home rows, trending, onboarding |
| Discover | `discover/movie`, `discover/tv`: `with_original_language`, `with_origin_country`, `with_genres`, `with_people/cast/crew`, date ranges, `watch_region`, `with_watch_providers`, `with_watch_monetization_types` (`flatrate`, `flatrate\|ads`), `vote_count.gte`, `sort_by` | Language rows, "New on <app>" (`fetchTitlesOnProvider`), genre browse, fresh alerts |
| Search | `search/multi`, `search/person` | Search |
| Details | `movie/{id}`, `tv/{id}` with `append_to_response=credits,watch/providers,external_ids`; `person/{id}` with `combined_credits,images`; `tv/{id}/season/{n}` | Detail screens, TV progress, caught-up rules |
| Extras | `*/videos`, `*/images` (`include_image_language=en,hi,null`), `*/recommendations`, `*/reviews` | Trailers, galleries, similar titles, reviews |
| Providers | `watch/providers/movie`, `watch/providers/tv` (per region), `*/{id}/watch/providers` | Provider catalogue and logos (`fetchProviderCatalog`), live availability, badges |

The app doesn't call `/changes`, `/configuration` or `/translations` at runtime. `TmdbCatalog.kt` holds a static copy of the watch regions and languages.

### 1.2 Fields actually read (`TmdbModels.kt`)

- **Title (list item):** id, media_type, title/name, overview, poster_path, backdrop_path, popularity, release_date / first_air_date, vote_average, genre_ids, original_language, origin_country.
- **Movie detail:** + runtime, vote_count, genres, production_countries, imdb_id / external_ids.imdb_id, credits, watch/providers.
- **TV detail:** + episode_run_time, number_of_seasons, number_of_episodes, origin_country, seasons[] (id, name, overview, air_date, episode_count, poster_path, season_number, vote_average), last/next_episode_to_air.
- **Episode:** id, name, overview, air_date, episode_number, season_number, runtime, still_path, vote_average, vote_count.
- **Credits:** cast (id, name, character, profile_path, known_for_department, popularity), crew (name, job).
- **Person:** id, name, biography, birthday, place_of_birth, profile_path, known_for_department, combined_credits (cast and crew with job/department), images.profiles.
- **Providers:** per region: link, flatrate / rent / buy / free / ads lists of (provider_id, provider_name, logo_path, display_priority, display_priorities[region]).
- **Videos:** key, name, site, type, official, iso_639_1, published_at.
- **Images:** file_path, vote_average, width, height. Sizes used: posters `w500`, backdrops `w1280`, provider logos `w154`.
- **Reviews:** author, content, created_at, rating. These are TMDB users' own writing. **They are not stored in our catalog** and stay live-only.

### 1.3 Regions and languages

- **Regions:** every TMDB watch region (`TmdbCatalog.watchRegions`). Featured: US, GB, **IN**, JP, KR, FR, DE, ES, CA, AU, BR, MX, IT. A legacy `GLOBAL` value is shown but not sent to TMDB.
- **Languages:** every TMDB language (`TmdbCatalog.languages`). The India focus is hi, ta, te, ml, kn, bn, mr, pa, gu (plus or, as in `TmdbTextLanguage`).
- **Text language:** for Indian languages and languages TMDB has no translations for, the app asks for **English** text (`TmdbTextLanguage.forRequest`). The language only selects the *original language* of the titles. In multi-language mode, `TmdbMultiLanguageInterceptor` sends up to 4 `with_original_language` values as parallel requests and merges the results.
- **Client caching today:** Room tables (`media_items`, `tv_episodes_cache`, `cached_people`, `cached_search_results`) plus in-memory TTLs of 6–12 h. Firestore holds **user** data only (users, tracked_media, tv_progress, collections, preferences, search_history, monetization), not catalog data.

---

## 2. Principles

1. **Provenance on every row.** Each row records its source, source ID, licence, fetch time, expiry time (for TMDB rows) and ingest run.
2. **TMDB rows are a cache, not the record.** They expire within 6 months (we use 150 days to leave margin) and can be purged with one command.
3. **Our data wins.** A field from our WatchPilot layer always beats a TMDB value, and survives every refresh.
4. **Strict accuracy.** We store what a source said, when it said it, and who said it. Unknown stays unknown (null); we don't guess. For example, "first seen on app" is never back-filled with a guessed date.
5. **India first.** The nine languages and region IN come before anything else.
6. **The app never depends on the store until a surface has passed shadow testing** (section 6).

---

## 3. Schema

The examples are Postgres-flavoured SQL. They map one-to-one to SQLite/D1 (see section 5). Three layers:

```
wp_*       permanent; ours (IDs, corrections, additions, observations)
open_*     permanent; openly licensed sources (Wikidata CC0, ...)
tmdb_*     cache; TTL <= 150 days; purgeable; display-only
```

A **resolver** view merges them per field: `watchpilot` > `open` > `tmdb` (section 5.2).

### 3.1 Shared columns (on every row of every layer)

```sql
source          text not null,      -- 'watchpilot' | 'wikidata' | 'tmdb' | 'justwatch_via_tmdb' | ...
source_id       text,               -- the source's own key (TMDB id, Wikidata QID, ...)
license         text not null,      -- 'watchpilot' | 'CC0' | 'TMDB-API-ToU-2023-10-20' | ...
fetched_at      timestamptz not null,
expires_at      timestamptz,        -- required for tmdb*/justwatch*; null for watchpilot/open
ingest_run_id   uuid,               -- which pipeline run wrote it
content_hash    text                -- hash of the normalized source payload; skips no-op writes
```

### 3.2 WatchPilot layer (permanent)

```sql
-- Our stable identity. Every other table points here, never at a TMDB id.
create table wp_title (
  wp_id           text primary key,          -- e.g. 'wpt_01J…' (ULID)
  kind            text not null check (kind in ('movie','series')),
  created_at      timestamptz not null,
  merged_into     text references wp_title  -- for duplicate merges
);
create table wp_person (wp_id text primary key, created_at timestamptz not null, merged_into text);

-- Crosswalk to outside IDs. Taken from an open source (Wikidata) where possible.
create table wp_external_id (
  wp_id        text not null,
  scheme       text not null,           -- 'tmdb_movie' | 'tmdb_tv' | 'tmdb_person' | 'imdb' | 'wikidata'
  value        text not null,
  source       text not null,           -- where we learned the mapping
  verified_by  text,                    -- person, when checked by hand
  primary key (scheme, value)
);

-- Field-level corrections and additions. These win over every other layer.
create table wp_override (
  id           bigserial primary key,
  entity       text not null,           -- 'title' | 'season' | 'episode' | 'person' | 'availability'
  wp_id        text not null,
  field        text not null,           -- e.g. 'original_language', 'release_date.IN', 'title.ta'
  value        jsonb,                   -- null + op='clear' means "this field is empty, don't fill it"
  op           text not null default 'set' check (op in ('set','clear')),
  reason       text not null,
  evidence_url text,                    -- non-TMDB evidence (distributor, censor board, platform page)
  author       text not null,
  created_at   timestamptz not null,
  superseded_by bigint references wp_override
);

-- What WE observed in our own app/pipeline. Our data, even when the trigger was a TMDB response.
create table wp_availability_observation (
  wp_id          text not null,
  region         char(2) not null,
  provider_key   text not null,         -- our canonical provider ('netflix', 'jiohotstar', ...)
  monetization   text not null,         -- 'flatrate' | 'free' | 'ads' | 'rent' | 'buy'
  first_seen_at  timestamptz not null,  -- first time the pipeline saw it: "first seen on app"
  last_seen_at   timestamptz not null,
  gone_at        timestamptz,           -- first run where it was missing (after 2 consecutive misses)
  observed_via   text not null,         -- 'tmdb_watch_providers' | 'streaming_availability' | 'platform_page' | 'manual'
  primary key (wp_id, region, provider_key, monetization, first_seen_at)
);
create table wp_provider (
  provider_key  text primary key, display_name text not null,
  tmdb_provider_ids int[]               -- mapping only; logos come from the provider or tmdb cache
);

-- Editorial and curated content: lists, tags, our own short descriptions.
create table wp_text (
  wp_id text, entity text, field text, lang text, value text not null,
  author text not null, created_at timestamptz not null,
  primary key (entity, wp_id, field, lang)
);
create table wp_list (
  list_id text, wp_id text not null, position int, note text,
  author text not null, created_at timestamptz not null,
  primary key (list_id, wp_id)
);

-- Regional release dates we record ourselves (e.g. a Tamil film's Kerala or overseas release).
create table wp_release (
  wp_id text not null, region char(2) not null, subregion text not null default '',  -- e.g. 'IN' + 'KL'; '' = whole country
  release_type text not null,          -- 'theatrical' | 'ott' | 'tv'
  release_date date not null, language text not null default '',    -- the version released; '' = original
  evidence_url text not null, author text not null, created_at timestamptz not null,
  primary key (wp_id, region, subregion, release_type, language)
);

-- Dubbed or subtitled versions, and where each one is available.
create table wp_language_version (
  wp_id text not null, language text not null,
  kind text not null check (kind in ('original','dub','subtitles')),
  region text not null default '', provider_key text not null default '',  -- '' = in general, not tied to a region or app
  evidence_url text not null, author text not null, created_at timestamptz not null,
  primary key (wp_id, language, kind, region, provider_key)
);
```

`first_seen_at` only means "our pipeline first saw it". It isn't the platform's launch date, and the UI should word it that way ("Spotted on Netflix 12 Dec"). Titles available before the pipeline's first run get `first_seen_at = first run`, plus a `before_tracking = true` flag the UI can use to hide the date. That keeps the data honest.

*Open question for review:* an observation log is our own record of when we saw something. But each observation is triggered by a TMDB/JustWatch response. Whether TMDB/JustWatch would treat it as "TMDB Content" is a question to settle in option A (0.4), before it's shown without TMDB attribution.

### 3.3 Open layer (permanent, openly licensed)

Wikidata's structured data is CC0 (**verify on wikidata.org before ingesting**). For Indian films and series it often has: labels in the Indian languages, original language, country, release dates, genre, cast and crew links, IMDb ID and TMDB ID properties. That gives us a TMDB↔IMDb↔Wikidata crosswalk that wasn't obtained from TMDB. The property numbers for the TMDB IDs (believed to be P4947 movie, P4983 TV series, P4985 person) are to be confirmed before use.

```sql
create table open_title (
  wp_id text not null, source text not null, source_id text not null,
  original_title text, original_language text, origin_countries text[],
  first_release_date date, genres text[], runtime_min int,
  labels jsonb,                    -- {"en":"…","ta":"…"}
  /* shared columns */ primary key (source, source_id)
);
create table open_credit (wp_id_title text, wp_id_person text, role text, character text, ord int, source text, source_id text);
create table open_person (wp_id text, source text, source_id text, name jsonb, birth_date date, birth_place text);
```

### 3.4 TMDB cache layer (TTL ≤ 150 days, purgeable)

These tables mirror what the app reads (section 1.2), keyed by TMDB ID, with `wp_id` filled in through the crosswalk.

```sql
create table tmdb_title (
  tmdb_kind text, tmdb_id bigint, wp_id text,
  title text, original_title text, overview text, original_language text,
  origin_countries text[], production_countries text[], genres int[],
  release_date date, first_air_date date, runtime_min int, episode_run_time int[],
  number_of_seasons int, number_of_episodes int, imdb_id text,
  popularity numeric, vote_average numeric, vote_count int,
  poster_path text, backdrop_path text,      -- paths only; never copied image files
  text_lang text not null default 'en',
  /* shared columns, expires_at NOT NULL */ primary key (tmdb_kind, tmdb_id, text_lang)
);
create table tmdb_season  (tmdb_tv_id bigint, season_number int, name text, overview text, air_date date, episode_count int, poster_path text, vote_average numeric, /* shared */ primary key (tmdb_tv_id, season_number));
create table tmdb_episode (tmdb_tv_id bigint, season_number int, episode_number int, name text, overview text, air_date date, runtime_min int, still_path text, vote_average numeric, vote_count int, /* shared */ primary key (tmdb_tv_id, season_number, episode_number));
create table tmdb_person  (tmdb_id bigint primary key, wp_id text, name text, biography text, birthday date, place_of_birth text, profile_path text, known_for_department text, popularity numeric /* shared */);
create table tmdb_credit  (tmdb_kind text, tmdb_id bigint, person_tmdb_id bigint, role text, character text, job text, department text, ord int /* shared */);
create table tmdb_image   (tmdb_kind text, tmdb_id bigint, image_type text, file_path text, iso_639_1 text, width int, height int, vote_average numeric /* shared */);
create table tmdb_video   (tmdb_kind text, tmdb_id bigint, site text, key text, name text, type text, official bool, iso_639_1 text, published_at timestamptz /* shared */);
create table tmdb_availability (               -- JustWatch via TMDB; attribution required when shown
  tmdb_kind text, tmdb_id bigint, region char(2), provider_id int, monetization text,
  display_priority int, tmdb_watch_link text,
  /* shared, source='justwatch_via_tmdb' */ primary key (tmdb_kind, tmdb_id, region, provider_id, monetization)
);
create table tmdb_provider (region char(2), provider_id int, name text, logo_path text, display_priority int /* shared */);
```

**Images:** we store **paths**, not files. The app keeps loading from `image.tmdb.org` while TMDB is a source. Images are owned by studios and uploaders, so copying them into R2/GCS would be both caching beyond the terms and a copyright problem. Our own images, later, come only from sources that license them (e.g. Wikimedia Commons with each file's own licence, or distributor press kits with permission), in an `wp_image` table with a `license` and `credit` column.

**Reviews:** not stored.

### 3.5 Languages

- `labels` / `wp_text` are keyed by BCP-47 code (`hi`, `ta`, `te`, `ml`, `kn`, `bn`, `mr`, `pa`, `gu`, `en`).
- `original_language` uses ISO 639-1 as TMDB does, so app logic doesn't change.
- TMDB text is fetched in `en` only for Indian-language titles, matching the app's current behaviour (`TmdbTextLanguage`). Other languages are added only when the app asks for them.

---

## 4. Ingest pipeline

### 4.1 Shape

```
scheduler ──► job queue ──► workers (rate-limited TMDB client) ──► staging ──► upsert (hash-checked) ──► layers
                                                    │
                                             dead-letter + run log
```

One codebase, three jobs: **backfill**, **incremental (changes)** and **expiry/refresh**. A fourth job, **purge**, is a single command that deletes every `tmdb_*` row and the TMDB-sourced crosswalk rows. It's tested in staging every month so we know it works.

### 4.2 Backfill (India first)

Order. Each step is resumable and has its own checkpoint.

1. **Open layer first** (no TMDB calls): Wikidata query for films and series whose original language is one of the nine, or whose country is India. This creates `wp_title` / `wp_person` and the crosswalk.
2. **TMDB discover, IN focus:** `discover/movie` and `discover/tv` once per language (`with_original_language` = each of the nine), plus `with_origin_country=IN`. `sort_by=primary_release_date.asc` (or `first_air_date.asc` for TV), sliced into **date windows**: TMDB discover stops at page 500, so each window is narrowed until its `total_pages` is under 500. Every unknown TMDB ID found here gets a new `wp_id`, and the crosswalk records `source='tmdb'`. That mapping is a TMDB-derived fact, so it's marked expirable too, unless it's also confirmed by Wikidata.
3. **Details** for each title: `movie/{id}` / `tv/{id}` with `append_to_response=credits,external_ids,watch/providers,videos,images` (one call instead of five). Seasons via `tv/{id}/season/{n}`.
4. **People** in the credits who aren't known yet: `person/{id}` (no `combined_credits` needed; we have the credits from the title side).
5. **Providers:** `watch/providers/{movie,tv}?watch_region=IN` for the provider list. Then the other featured regions, after IN is stable.

**Size, rough estimate** (to be confirmed by the `total_results` from step 2, not by a coverage audit): tens of thousands of Indian-language titles, mostly movies. At 50k titles × ~1.3 calls each ≈ 65k calls, plus ~3–5k discover pages, plus people. At our cap of 15 req/s that's **about 1.5–3 hours** of calls for IN. It can run overnight in chunks.

### 4.3 Incremental updates

- **Daily:** `movie/changes`, `tv/changes`, `person/changes` with `start_date` = last checkpoint (the endpoints cover at most 14 days per call; we use 1–2 days), all pages. Keep only IDs that are in our store, and re-fetch their details. Unknown IDs are ignored. New titles arrive through step 6 instead.
- **New titles:** daily `discover` over the last 30 days of release/air dates for the nine languages, plus `movie/upcoming` / `now_playing` with `region=IN`.
- **Availability:** the changes feed isn't a reliable signal for provider changes, so availability is refreshed by tier:
  - **hot** (released ≤ 1 year ago, or in any app row in the last 7 days): daily
  - **warm** (≤ 5 years): weekly
  - **cold**: monthly

  Each refresh writes `tmdb_availability`, and the diff against the previous snapshot updates `wp_availability_observation` (`first_seen_at`, `last_seen_at`, `gone_at` after two consecutive misses, to ride out JustWatch flapping).
- **Expiry sweep (daily):** rows with `expires_at < now() + 14 days` are re-fetched if the title is still used. Otherwise they're deleted. A hard delete runs at `expires_at`, so nothing TMDB-sourced is ever older than 150 days (limit: 180).

### 4.4 Rate limits, retries, idempotency

- **Client-side rate limit:** a token bucket at **15 req/s**, with at most 8 requests in flight. That's well under TMDB's stated ~40 req/s ceiling, and it's configurable. One bucket is shared by all workers, so parallel jobs can't add up.
- **429 / 5xx:** honour `Retry-After` when present. Otherwise use exponential backoff with full jitter (1 s → 2 → 4 → … capped at 60 s), up to 6 tries. Then the item goes to the **dead-letter** table with the error, and is retried by the next run. A 404 marks the TMDB ID `gone` (the title was removed on TMDB) and schedules deletion of its cache rows. It's never retried in a loop.
- **Circuit breaker:** if more than 20 % of calls in a 1-minute window fail, the run pauses for 10 minutes. It stops after 3 trips and alerts (email/log).
- **Idempotency:**
  - every write is an upsert on the natural key (`(tmdb_kind, tmdb_id, …)`)
  - `content_hash` on the normalized payload: an unchanged payload only bumps `fetched_at`/`expires_at`, with no row churn
  - each job keeps a **checkpoint** (date window + page, or ID cursor), so a crashed run resumes and never double-counts
  - observations are derived from snapshot diffs inside one transaction per title, so re-running a day gives the same result
- **The API key** for ingest is a separate TMDB key, held as a server secret (same pattern as `server/streaming-proxy`). *Creating it needs approval.*

---

## 5. Storage options

Sizes for IN-first: ~50k titles, ~500k episodes, ~150k people, ~1–2M credit rows, ~0.5M availability rows. That's **~2–5 GB** with indexes. No image files.

Costs are rough list prices as remembered at the time of writing. **Re-check current pricing before approval.** Nothing here has been signed up for.

| Option | Fits how | Rough monthly cost | Notes |
|---|---|---|---|
| **A. Cloudflare D1 + Workers (+ Queues, Cron)** | Ingest as Cron + Queue consumers; read API as a Worker with App Check (same pattern as `streaming-proxy`) | **~$5** (Workers Paid plan; D1 and Queues usage at this size within included quotas) | Already in use for `streaming-proxy`. D1 is SQLite (10 GB per database cap: fine), with no `jsonb`/arrays (store JSON text). Worker CPU limits mean backfill runs in small queue batches. |
| **B. Managed Postgres (Neon / Supabase) + small job runner** | Postgres schema as written; ingest via GitHub Actions cron or a small VM/container; API via Worker or Cloud Run | **$0–25** (free tiers may fit the early phases; ~$19–25 paid tiers) | Best query power (joins, `jsonb`, full-text search). One more vendor. |
| **C. Cloud SQL Postgres (same GCP project as Firebase)** | Same as B, inside GCP; Cloud Run jobs + Cloud Scheduler | **~$10–30** (smallest instance + storage; more with HA) | One cloud bill with Firebase. Pays for an always-on instance. |
| **D. Firestore (existing)** | Catalog collections next to user data | **$5–50+**, driven by reads | No joins, so the resolver merge is costly. Per-document read cost grows with app traffic if the app reads it directly. Not recommended as the catalog's source of truth. |

**Recommendation: A (Cloudflare D1 + Workers)** for phases 1–4: lowest cost, infrastructure we already run, and one place for both ingest and the read API. If D1's limits start to hurt (complex queries, search), move to **B**. The schema is plain SQL, so the move is a dump/load.

### 5.1 Read API (if A or B)

`GET /v1/titles/{wp_id}`, `GET /v1/titles?lang=ta&region=IN&provider=netflix&since=…`, `GET /v1/people/{wp_id}`, `GET /v1/titles/{wp_id}/seasons/{n}`, `GET /v1/providers?region=IN`. Responses carry `attribution: ["TMDB","JustWatch"]` whenever any field came from those layers, so the app knows to show the credits.

### 5.2 Resolver (WatchPilot data wins)

For each field:

1. the latest non-superseded `wp_override` (`set` → that value; `clear` → null, and no lower layer may fill it)
2. `wp_text` / own additions
3. `open_*` (Wikidata), only for fields we've marked as trusted per source
4. `tmdb_*`, only if `expires_at > now()`

The resolver also returns per-field provenance, used for debugging and for the attribution flag. When a TMDB refresh changes a field that has an active override, the pair goes on a **review queue**. The override still wins, but a person checks whether it's still right. That's how corrections stay accurate over time.

---

## 6. App switch-over (gradual)

**API, not direct reads.** The app should call our read API (5.1), not read Firestore/D1 directly:

- Source changes (TMDB → WatchPilot → open) happen server-side, without app releases.
- TTL, purge and attribution are enforced in one place.
- No catalog read costs tied to Firestore document reads.
- The App Check pattern already exists (`streaming-proxy`).

The cost: one more network hop, and the app needs fallback logic. The fallback is the existing direct TMDB path, which stays in the app until a surface is fully switched.

Steps, one surface at a time, each behind a server-side flag:

1. **Shadow:** the app still uses TMDB. For a small share of sessions it also calls our API in the background and logs differences. Nothing is shown from our API.
2. **Canary:** one low-risk surface reads from our API with TMDB fallback. Candidate: **"New on <app> in India"** (`fetchTitlesOnProvider`), which also gains the "first seen" date.
3. **Expand:** home language rows → title details → seasons/episodes → people → search, last.
4. **Remove** the direct TMDB call for a surface only after 2 releases without fallbacks firing more than a set threshold.

Attribution (TMDB logo and notice, JustWatch credit) stays wherever data from those layers is shown, whatever path it came through.

---

## 7. Phased plan

Sizes: **S** ≈ 1–3 days, **M** ≈ 1–2 weeks, **L** ≈ 3+ weeks, of focused work. Every phase ends with a review. Every *needs approval* item waits for the user.

| Phase | What | Size | Needs approval |
|---|---|---|---|
| **0. Decisions** | (a) Option A: licence request sent to TMDB 18 Dec 2026, awaiting reply; B is the default meanwhile. (b) Decide on JustWatch: partner contact or keep provider data TMDB-only. (c) Pick storage (5). (d) Re-check the JustWatch terms page. | S (mostly the user's time) | Contacting TMDB/JustWatch; any spend |
| **1. Schema + local prototype** | SQL schema, resolver, ingest client with rate limiter/retries/checkpoints, run against a **local** SQLite file with a handful of titles. Unit tests for the resolver and idempotency. No cloud. | M | Using a TMDB key for local testing (existing dev key or a new one) |
| **2. Open layer + crosswalk** | Wikidata import for the nine languages, `wp_title`/`wp_person`, crosswalk. Local only. | M | — |
| **3. Hosted store + IN backfill** | Create the D1/Postgres database, Worker cron/queues, secrets; run the IN backfill; purge job tested. | M | **Creating cloud resources, API key, monthly cost** |
| **4. Incremental + availability observations** | Changes jobs, tiered availability refresh, "first seen" log, expiry sweep, alerts. | M | Deploys |
| **5. WatchPilot data tools** | Override entry (start: SQL scripts + a CSV import with evidence URLs; later a small admin page), review queue. | S–M | Any admin page that's reachable online |
| **6. Read API + shadow mode** | `/v1` endpoints with App Check; app shadow calls behind a flag; diff dashboard. | M | Deploy; an app release |
| **7. Gradual switch** | Canary → expand surface by surface (6). | L | Each app release |
| **8. TMDB off (per field)** | Only for fields covered by WatchPilot/open data, or by a signed agreement (option A). Images and provider availability are the hard parts: they need licensed sources first. | L, open-ended | Yes |

## 8. Risks

- **Terms:** the biggest risk. Covered in section 0. TMDB can end the licence "at any time for any reason", which is why the purge job matters.
- **Ads and the commercial clause:** already relevant to the shipped app. Raise with TMDB regardless of this project.
- **Accuracy of WatchPilot data:** overrides need evidence URLs and the review queue. Wikidata labels in Indian languages vary in quality, so they're "trusted" per field only after spot checks.
- **Provider flapping:** JustWatch data can drop and return. Two-miss rule before `gone_at`.
- **Cost creep:** with API reads tied to traffic, the Worker plan covers a lot, but set a usage alert before the canary.

---

## 9. Build plan: regional layer first (added 2026-12-18)

The user decided to start building now, while TMDB's licence reply waits (likely not before early January). This section **replaces the order in section 7** for the next months. Sections 3–6 remain the long-term target. This plan starts narrow: a **regional layer** on top of TMDB, not a TMDB replacement.

It has to run alongside the top priority for the next three months: **retention** (day-7 target 15–20 %, about 1,000 weekly active users). So the first phase is small, needs no cloud resources, and reuses work already done each week.

### 9.1 Facts this plan rests on

- Anything seeded from TMDB stays under TMDB's terms (section 0): the 6-month limit, attribution, and the non-commercial licence until a commercial agreement is signed. That includes provider data from JustWatch delivered through TMDB.
- **Posters are the hardest gap.** Almost all of them come through TMDB, and there's no good open alternative. Posters, cast and the other basics stay TMDB-supplied until a licence or another source exists.
- Text metadata can partly come from open sources such as Wikidata (CC0, to be verified, section 3.3).
- **The regional layer is ours:** platform, release date, language, dubbed versions and curated picks for Indian regional titles, checked by us on the platforms' own pages and linked to TMDB **only by ID**.

### 9.2 First ingest: the Friday OTT checks

Every Friday, wp-marketing hand-checks the week's regional OTT releases on each platform's own page for the WhatsApp channel post (format: `public/campaign/whatsapp-friday/FORMAT.md` in the main checkout). Today those checks are thrown away once the post goes out. Phase R1 keeps them.

**Where they live at first: a file in the repo.** That means no database, no deploy and no cost, and git history gives us the author and the date. One file per Friday: `catalog/checks/YYYY-MM-DD.csv`.

| Column | Example | Notes |
|---|---|---|
| `checked_at` | `2026-12-18T15:40+05:30` | When the page was checked |
| `checked_by` | `wp-marketing` / a person's name | The author |
| `title` | `Example Title` | As shown on the platform |
| `kind` | `movie` / `series` | |
| `season` | `2` | Series only |
| `tmdb_kind`, `tmdb_id` | `movie`, `123456` | **The only link to TMDB.** Blank if it isn't on TMDB, or no match yet. |
| `original_language` | `ta` | ISO 639-1 |
| `platform` | `jiohotstar` | Our canonical provider key (`wp_provider`) |
| `region` | `IN` | |
| `release_type` | `ott` | `ott` / `theatrical` |
| `available_from` | `2026-12-19` | The date the platform page shows |
| `audio_languages` | `ta,te,hi` | All audio languages listed on the page (dubs) |
| `monetization` | `flatrate` | `flatrate` / `free` / `ads` / `rent` / `buy` |
| `evidence_url` | the platform's title page | **Required** |
| `pick` | `yes` | In our curated list for the week |
| `note` | `All 8 episodes` | Optional; our own words |

Rules match the WhatsApp format: only facts read on the platform's page, and a blank rather than a guess. Genre and lead cast stay **out** of the file, because the app takes them from TMDB.

A small validator script, run locally or in CI, checks the columns, codes, dates and that every row has an evidence URL. It loads the files into a local SQLite file using the section 3.2 tables:
- each row becomes an `wp_availability_observation` with `observed_via='platform_page'`, `first_seen_at = checked_at`
- `wp_release`
- one `wp_language_version` per audio language
- `wp_list` entries for the week's picks (`list_id = 'friday-YYYY-MM-DD'`)

Re-running the load gives the same result: the key is title + platform + region + date.

**Caveat:** each platform's own terms may limit automated checks of their pages. R1 is manual on purpose. Read those terms before any automation (R4).

### 9.3 Schema changes (on top of section 3)

- `wp_provider`: add `aliases text[]` (e.g. "Disney+ Hotstar" → `jiohotstar`) and `homepage_url`.
- `wp_availability_observation`: add `evidence_url text`, `checked_by text`, `available_from date` (the platform's own date, not our `first_seen_at`).
- `wp_title`: may exist **without** a TMDB ID. Regional titles missing from TMDB are a real case, and the crosswalk stays optional.
- New `wp_check_batch (batch_id, file_path, git_commit, loaded_at, rows, errors)`: a record of each load.
- New `compare_result (run_date, field, language, sample_size, covered, matched, mismatches jsonb)`: output of the nightly comparison (9.5).

### 9.4 App side: TMDB becomes one provider among several (for wp-5.8, later)

The plan only describes this here. The app work goes to wp-5.8 when it's scheduled.

```kotlin
interface CatalogProvider {
    val id: String                                   // "tmdb", "watchpilot"
    suspend fun title(ref: TitleRef): TitleData?     // basics: title, poster, overview, cast...
    suspend fun availability(ref: TitleRef, region: String): List<Availability>?
    suspend fun releases(ref: TitleRef, region: String): List<Release>?
    suspend fun languageVersions(ref: TitleRef): List<LanguageVersion>?
    suspend fun list(query: ListQuery): List<TitleRef>?  // e.g. "new on OTT this week, ta, IN"
}
// TitleRef carries tmdbKind/tmdbId and, when known, our wpId.
// Every value returned carries its source, so the UI can show the right attribution.
```

- **`TmdbCatalogProvider`** wraps today's `TmdbClient` / `MediaRepository` calls, with no behaviour change.
- **`WatchPilotCatalogProvider`** reads the regional layer. For R2 that's a small JSON snapshot. Where it's hosted is a decision for R2.
- **`MergedCatalog`** merges per field. TMDB supplies the basics (title, poster, cast, overview). Our catalog wins where it has data **and** its switch is on: regional availability, release dates, dubs, picks. If the WatchPilot provider fails or has nothing, it falls back to TMDB.
- **Switches, per field and language.** They live in Firebase Remote Config, so a bad switch can be undone without an app update. Remote Config isn't in the app yet: adding the dependency is part of the wp-5.8 work.
  - `watchpilot_catalog.where_to_watch.languages = "ta"` (where-to-watch for Tamil titles comes from our catalog)
  - `watchpilot_catalog.release_dates.languages = ""`
  - `watchpilot_catalog.dubs.enabled = false`
  - `watchpilot_catalog.friday_row.enabled = false` (an in-app "New on OTT this weekend" row from the Friday picks)
  - `watchpilot_catalog.rollout_percent = 0` (for the optional retention test in 9.5)
- **The base provider swap** (posters, cast and the rest from somewhere other than TMDB) happens later: if TMDB says no, or once coverage allows. The interface allows it without UI changes.
- **Attribution:** the TMDB and JustWatch credits stay wherever their data is shown. Our own rows need no third-party credit.

### 9.5 Comparing the two sources: on the server, not on phones

- A **nightly job** takes a sample of regional titles: every title in the last 8 weeks of checks, plus a rotating random sample. It compares our record with TMDB's watch-provider and release data for the same TMDB ID, and writes `compare_result` for each field and language:
  - **coverage:** titles we have that TMDB lacks, and the reverse
  - **match rate**
  - **mismatches:** wrong platform, date off by more than 1 day, missing dub
- **A switch flips only when its field passes a set bar:** for example ≥ 95 % match on the sampled titles over 2 consecutive weeks, with at least 30 titles in the sample. The disagreements are reviewed by hand. On a disagreement our own evidence-backed row is usually right, because release dates in India slip, but we check.
- **Optional retention test:** `watchpilot_catalog.rollout_percent = 5` sends about 5 % of users to our catalog for the switched fields. Compare day-7 retention in GA4, and filter the WatchPilot stream first, since the property is shared. At ~1,000 weekly active users, 5 % is ~50 users a week. That's too few to see a retention difference for several weeks, so treat it as a safety check (no drop) rather than proof of a gain.
- Where it runs: R3 runs it **locally** (a script against the repo's SQLite file and a dev TMDB key). R4 moves it to a server job. Server jobs and keys need approval.

### 9.6 Phases and sizes

Sizes: **S** ≈ 1–3 days, **M** ≈ 1–2 weeks, of focused work.

| Phase | What | Size | Runs alongside retention? | Needs approval |
|---|---|---|---|---|
| **R1. Keep the Friday checks** | CSV format + validator + local SQLite load, section 3.2 tables + 9.3 changes. wp-marketing logs each Friday's checks (≈ 15–30 min a week on top of the post). Back-fill 18 Dec. | **S** (2–3 days) + 30 min/week | Yes: no app change, no cloud | — |
| **R2. Regional layer in the app** | `CatalogProvider` + `MergedCatalog`, Remote Config switches (all off), WatchPilot catalog JSON snapshot. Default use: an in-app "New on OTT this weekend" row from the Friday picks. It also serves retention as a reason to open the app weekly. | **M** (1–2 weeks, wp-5.8) | Yes, if scheduled as a retention feature | Hosting the snapshot (e.g. Firebase Hosting / a Worker); app release |
| **R3. Local comparison** | Comparison script, `compare_result`, a weekly report: coverage and match rate per field and language. | **S** | Yes | Using a TMDB dev key |
| **R4. Hosted store + nightly job** | Move to D1 (section 5) once R1–R3 show value; nightly comparison; review the platforms' terms before any automated checks. | **M** | Better after the retention push | Cloud resources, keys, monthly cost (~$5) |
| **R5. Flip switches** | Field by field, after the bar in 9.5; optional 5 % rollout. | **S** per field | Yes | Each flip (Remote Config change) |
| **R6. Wider coverage** | More languages and platforms; Wikidata text for titles TMDB lacks (section 3.3); our own picks history. | **M–L**, ongoing | Later | — |
| **R7. Base provider swap** | Only if TMDB declines a licence, or coverage allows. Posters need a licensed source first. | **L** | Later | Yes |

Over the next three months: **R1 now, R2 and R3 in January–February**, R4 when they've shown value. Everything from R4 on waits for the user's go-ahead and the TMDB reply.

### 9.7 Making money from the data (later phases)

In this order:

1. **(a) Our own products first.** Better regional lists in the app and on the WhatsApp channel. They make **sponsored placements** possible: OTT apps or producers pay to feature a release. Placements are **always clearly labelled** as sponsored, and never change the facts in the list (date, platform, language).
2. **(b) An embeddable "Streaming this week in <language>" box** for regional news and film sites. Free with a "Powered by WatchPilot" credit, later paid or sponsored.
3. **(c) Paid data or reports** for regional producers and OTT marketers, once the data has depth and history (e.g. which languages get dubs, release slippage).
4. **(d) A public API, last,** and only if there's demand.

**Caveats, to review before (b)–(d):**
- **Platform terms:** each platform's terms may limit reselling or redistributing data checked on its pages. Review them before (b)–(d).
- **No TMDB or JustWatch data in anything we give to others.** TMDB's licence can't be sublicensed (API ToU 1.A, 1.C), so (b)–(d) can carry only our own and openly licensed data. In particular, **no TMDB posters** in the embed box unless a TMDB agreement allows it. Posters could come from the platforms' or distributors' press material, with permission.
- **Sponsored labels:** placements follow the ad-disclosure rules of where they appear (WhatsApp channel, app, partner sites).
- **No over-promising:** none of this changes what the app or channel promises. The app is free but has ads (see FORMAT.md).

### 9.8 Where the data is stored, and how the app reads it (added 2026-12-18)

**Today (R1): no database to provision.** The CSV files in git are the source of truth. The loader builds a SQLite file locally, which nobody but us reads. That's enough while the data is a few dozen titles a week. Schema for review: [catalog/SCHEMA.md](../catalog/SCHEMA.md).

**When the app needs it (R2), the options:**

| Option | What it is | Needs provisioning? | Rough cost | Fits when |
|---|---|---|---|---|
| **1. Static JSON snapshot** (recommended for R2) | The loader also writes one file, e.g. `catalog/v1/IN.json` (titles, platforms, dates, dubs, picks). It's hosted as a static file, and the app downloads and caches it. | Yes, but small: enable Firebase Hosting in the existing Firebase project, **or** a Cloudflare Pages/R2 site on the existing Cloudflare account | Free tiers at this size (≈ 500 titles a year, under 200 KB) | Lists like "New on OTT this weekend", where-to-watch for checked titles |
| **2. Cloudflare D1 + Worker API** | The same SQLite schema in D1, read through a small Worker, with App Check as in `streaming-proxy` | Yes: D1 database, Worker, secrets | Free plan may cover it; ~$5/month Workers Paid when cron jobs or limits need it (check current pricing) | Per-title lookups over thousands of titles, search, the nightly comparison (R4) |
| **3. Firestore collection** | Catalog documents next to the user data, read with the Firebase SDK the app already has | Rules change, plus a server-side write path (a service-account key: needs approval) | Free tier is 50k reads a day; then pay per read | Not recommended: no joins, and the cost grows with app traffic |
| **4. Managed Postgres** (Neon / Supabase) | Full SQL | Yes: new vendor account | $0–25/month | Only if D1's limits start to hurt |

**Does the app need an API?** Not at first. The snapshot in option 1 is a **read-only, versioned file**. To the app it behaves like a tiny API: one URL, a fixed JSON shape, cached on the phone. `WatchPilotCatalogProvider` (9.4) reads it. When the data outgrows one file, the same JSON shape is served by the Worker in option 2 (`/v1/...`, section 5.1), and the app code doesn't change. No personal data is in the snapshot.

**Provisioning steps, each needing the user's OK when R2 starts:** choose Firebase Hosting or Cloudflare for the snapshot, create the site, and add a publish step (by hand at first: the loader writes the file and we upload it).
