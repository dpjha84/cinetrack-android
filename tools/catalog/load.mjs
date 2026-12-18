#!/usr/bin/env node
// WatchPilot catalog, phase R1: validate catalog/checks/*.csv and build catalog/build/catalog.sqlite.
//
//   node tools/catalog/load.mjs                 validate + build (fails on unregistered titles)
//   node tools/catalog/load.mjs --assign-ids    also register new titles in catalog/titles.csv
//   node tools/catalog/load.mjs --check-only    validate, write nothing
//
// The database is rebuilt from the files every run, so running it twice gives the same tables.
// Design: docs/watchpilot-catalog-design.md, section 9. Node 22.13+ (uses the built-in node:sqlite).

import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

export const CHECK_COLUMNS = [
  'checked_at', 'checked_by', 'title', 'kind', 'season', 'tmdb_kind', 'tmdb_id', 'original_language',
  'platform', 'region', 'release_type', 'available_from', 'audio_languages', 'audio_source', 'monetization',
  'evidence_url', 'pick', 'note',
];
const TITLE_COLUMNS = ['wp_id', 'kind', 'title', 'original_language', 'tmdb_kind', 'tmdb_id', 'created_at'];
const PROVIDER_COLUMNS = ['provider_key', 'display_name', 'aliases', 'homepage_url', 'other_domains'];

// The app's Indian focus languages first; other ISO 639-1 codes are accepted with a warning.
const FOCUS_LANGUAGES = new Set(['hi', 'ta', 'te', 'ml', 'kn', 'bn', 'mr', 'pa', 'gu', 'or', 'as']);
const OTHER_KNOWN_LANGUAGES = new Set(['en', 'ur', 'sa', 'bho', 'ko', 'ja', 'es', 'fr', 'de', 'zh', 'it', 'pt', 'tr', 'ar']);
const MONETIZATION = new Set(['flatrate', 'free', 'ads', 'rent', 'buy']);
const RELEASE_TYPES = new Set(['ott', 'theatrical']);
const AUDIO_SOURCES = { page: 'platform_page', post: 'channel_post' };

// ---------- CSV ----------

/** RFC 4180 CSV: quoted fields, doubled quotes, CRLF or LF. Returns rows of strings. */
export function parseCsv(text) {
  if (text.charCodeAt(0) === 0xfeff) text = text.slice(1);
  const rows = [];
  let row = [], field = '', i = 0, quoted = false;
  while (i < text.length) {
    const c = text[i];
    if (quoted) {
      if (c === '"' && text[i + 1] === '"') { field += '"'; i += 2; continue; }
      if (c === '"') { quoted = false; i++; continue; }
      field += c; i++; continue;
    }
    if (c === '"' && field === '') { quoted = true; i++; continue; }
    if (c === ',') { row.push(field); field = ''; i++; continue; }
    if (c === '\r' && text[i + 1] === '\n') i++;
    if (c === '\n' || c === '\r') { row.push(field); rows.push(row); row = []; field = ''; i++; continue; }
    field += c; i++;
  }
  if (quoted) throw new Error('CSV ends inside a quoted field');
  if (field !== '' || row.length) { row.push(field); rows.push(row); }
  return rows.filter(r => !(r.length === 1 && r[0].trim() === ''));
}

function csvField(v) {
  const s = v == null ? '' : String(v);
  return /[",\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}
export function toCsv(header, records) {
  return [header.join(','), ...records.map(r => header.map(h => csvField(r[h])).join(','))].join('\n') + '\n';
}

/** Rows as objects keyed by the header. Throws if the header doesn't match `expected` exactly. */
function readTable(file, expected) {
  const rows = parseCsv(fs.readFileSync(file, 'utf8'));
  if (!rows.length) throw new Error(`${file}: empty file, expected header ${expected.join(',')}`);
  const header = rows[0].map(h => h.trim());
  if (header.join(',') !== expected.join(',')) {
    throw new Error(`${file}: header must be exactly\n  ${expected.join(',')}\nfound\n  ${header.join(',')}`);
  }
  return rows.slice(1).map((r, idx) => {
    const o = { __line: idx + 2 };
    expected.forEach((h, j) => { o[h] = (r[j] ?? '').trim(); });
    if (r.length !== expected.length) o.__width = r.length;
    return o;
  });
}

// ---------- helpers ----------

const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/;
const ISO_DATETIME = /^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?(Z|[+-]\d{2}:\d{2})$/;

export function isValidDate(s) {
  const m = ISO_DATE.exec(s);
  if (!m) return false;
  const d = new Date(Date.UTC(+m[1], +m[2] - 1, +m[3]));
  return d.getUTCFullYear() === +m[1] && d.getUTCMonth() === +m[2] - 1 && d.getUTCDate() === +m[3];
}
export function isValidDateTime(s) {
  const m = ISO_DATETIME.exec(s);
  return !!m && isValidDate(m[1]) && +m[2] < 24 && +m[3] < 60 && (m[4] == null || +m[4] < 60);
}
/** Title key for matching: lower case, punctuation and spacing folded. */
export function normalizeTitle(t) {
  return t.normalize('NFKC').toLowerCase().replace(/[\u2018\u2019'`".,:;!?()\[\]-]/g, ' ').replace(/\s+/g, ' ').trim();
}
function hostOf(url) {
  try { return new URL(url).hostname.replace(/^www\./, ''); } catch { return null; }
}
function newWpId() {
  const alphabet = '0123456789abcdefghjkmnpqrstvwxyz';
  const bytes = crypto.randomBytes(16);
  return 'wpt_' + Array.from(bytes, b => alphabet[b % 32]).join('');
}

// ---------- validation ----------

/**
 * Checks one row of a checks file. Returns { errors, warnings } as message arrays.
 * `ctx` = { providers: Map(key -> provider), fileDate: 'YYYY-MM-DD' }
 */
export function validateCheckRow(r, ctx) {
  const errors = [], warnings = [];
  const req = (f) => { if (!r[f]) errors.push(`${f} is required`); return !!r[f]; };

  if (r.__width !== undefined) errors.push(`has ${r.__width} columns, expected ${CHECK_COLUMNS.length}`);

  if (req('checked_at') && !isValidDateTime(r.checked_at)) {
    if (isValidDate(r.checked_at)) warnings.push('checked_at has a date but no time');
    else errors.push(`checked_at "${r.checked_at}" must look like 2026-12-18T15:40+05:30`);
  }
  req('checked_by');
  req('title');

  if (req('kind') && !['movie', 'series'].includes(r.kind)) errors.push(`kind must be movie or series, not "${r.kind}"`);
  if (r.kind === 'series') {
    if (!r.season) warnings.push('season not recorded');
    else if (!/^[1-9]\d*$/.test(r.season)) errors.push('season must be a whole number from 1, or blank if not recorded');
  } else if (r.kind === 'movie' && r.season) {
    errors.push('season must be blank for a movie');
  }

  if (r.tmdb_kind || r.tmdb_id) {
    if (!r.tmdb_kind || !r.tmdb_id) errors.push('tmdb_kind and tmdb_id go together: fill both or neither');
    else {
      if (!['movie', 'tv'].includes(r.tmdb_kind)) errors.push('tmdb_kind must be movie or tv');
      else if ((r.kind === 'movie') !== (r.tmdb_kind === 'movie')) errors.push(`tmdb_kind ${r.tmdb_kind} doesn't fit kind ${r.kind}`);
      if (!/^[1-9]\d*$/.test(r.tmdb_id)) errors.push('tmdb_id must be a number');
    }
  }

  const lang = (code, field) => {
    if (!/^[a-z]{2,3}$/.test(code)) { errors.push(`${field} "${code}" must be a lower-case ISO 639 code such as ta`); return; }
    if (!FOCUS_LANGUAGES.has(code) && !OTHER_KNOWN_LANGUAGES.has(code)) warnings.push(`${field} "${code}" is not a language we've seen before; check it`);
  };
  if (req('original_language')) lang(r.original_language, 'original_language');

  let provider = null;
  if (req('platform')) {
    provider = ctx.providers.get(r.platform);
    if (!provider) errors.push(`platform "${r.platform}" is not in catalog/providers.csv (keys: ${[...ctx.providers.keys()].join(', ')})`);
  }
  if (req('region') && !/^[A-Z]{2}$/.test(r.region)) errors.push('region must be a two-letter upper-case country code such as IN');
  if (req('release_type') && !RELEASE_TYPES.has(r.release_type)) errors.push('release_type must be ott or theatrical');

  if (!r.available_from) warnings.push('date on the platform page not recorded, so no release date is stored');
  else {
    if (!isValidDate(r.available_from)) errors.push(`available_from "${r.available_from}" must be a real date, YYYY-MM-DD`);
    else if (isValidDate(r.checked_at.slice(0, 10))) {
      const days = (Date.parse(r.available_from) - Date.parse(r.checked_at.slice(0, 10))) / 86_400_000;
      if (days > 30) warnings.push(`available_from is ${days} days after the check; is the date right?`);
      if (days < -60) warnings.push(`available_from is ${-days} days before the check; an older title?`);
    }
  }

  if (r.audio_languages) {
    const list = r.audio_languages.split(',').map(s => s.trim());
    list.forEach(c => lang(c, 'audio_languages'));
    if (new Set(list).size !== list.length) errors.push('audio_languages lists a language twice');
    if (r.original_language && !list.includes(r.original_language)) {
      warnings.push(`audio_languages doesn't include the original language ${r.original_language}`);
    }
    if (!r.audio_source) errors.push('audio_source is required with audio_languages: page or post');
  }
  if (r.audio_source && !(r.audio_source in AUDIO_SOURCES)) errors.push('audio_source must be page, post or blank');
  if (r.audio_source === 'post') warnings.push('audio languages come from the channel post, not the platform page');

  if (!r.monetization) warnings.push('monetization not recorded');
  else if (!MONETIZATION.has(r.monetization)) errors.push(`monetization must be one of ${[...MONETIZATION].join(', ')} or blank`);

  if (req('evidence_url')) {
    const host = hostOf(r.evidence_url);
    if (!host || !r.evidence_url.startsWith('https://')) errors.push('evidence_url must be a full https:// link to the platform page');
    else if (provider) {
      const domains = [hostOf(provider.homepage_url), ...(provider.other_domains || '').split('|').map(s => s.trim()).filter(Boolean)].filter(Boolean);
      if (domains.length && !domains.some(d => host === d || host.endsWith('.' + d))) {
        warnings.push(`evidence_url is on ${host}, not ${domains.join(' or ')}; it should be the platform's own page`);
      }
      if (/[?&](search_query|q|query|search)=/i.test(r.evidence_url)) warnings.push('evidence_url is a search page, not the title page');
    }
  }

  if (r.pick && !['yes', 'no'].includes(r.pick)) errors.push('pick must be yes, no or blank');

  if (ctx.fileDate && isValidDate((r.checked_at || '').slice(0, 10))) {
    const gap = Math.abs(Date.parse(r.checked_at.slice(0, 10)) - Date.parse(ctx.fileDate)) / 86_400_000;
    if (gap > 2) warnings.push(`checked_at is ${gap} days from the file's date ${ctx.fileDate}`);
  }
  return { errors, warnings };
}

// ---------- load ----------

function gitCommitFor(file) {
  try {
    const out = execFileSync('git', ['log', '-1', '--format=%H', '--', file], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
    return out || null;
  } catch { return null; }
}

/**
 * Reads catalog files under `root`, validates them and (unless checkOnly) builds the SQLite db.
 * Returns { errors, warnings, stats, newTitles }. Never writes the db or titles.csv when there are errors.
 */
export async function loadCatalog({ root, dbPath, assignIds = false, checkOnly = false, now = new Date().toISOString(), log = () => {} }) {
  const errors = [], warnings = [];
  const providerRows = readTable(path.join(root, 'providers.csv'), PROVIDER_COLUMNS);
  const providers = new Map();
  for (const p of providerRows) {
    if (!/^[a-z0-9-]+$/.test(p.provider_key)) errors.push(`providers.csv line ${p.__line}: bad key "${p.provider_key}"`);
    if (providers.has(p.provider_key)) errors.push(`providers.csv line ${p.__line}: duplicate key ${p.provider_key}`);
    providers.set(p.provider_key, p);
  }

  const titlesFile = path.join(root, 'titles.csv');
  const titles = readTable(titlesFile, TITLE_COLUMNS);
  const byTmdb = new Map(), byName = new Map(), byId = new Map();
  const nameKey = (kind, title, lang) => `${kind}|${lang}|${normalizeTitle(title)}`;
  for (const t of titles) {
    if (byId.has(t.wp_id)) errors.push(`titles.csv line ${t.__line}: duplicate wp_id ${t.wp_id}`);
    byId.set(t.wp_id, t);
    if (t.tmdb_id) byTmdb.set(`${t.tmdb_kind}:${t.tmdb_id}`, t);
    byName.set(nameKey(t.kind, t.title, t.original_language), t);
  }

  const checksDir = path.join(root, 'checks');
  const files = fs.existsSync(checksDir) ? fs.readdirSync(checksDir).filter(f => f.endsWith('.csv')).sort() : [];
  const batches = [], checks = [];
  const newTitles = [];
  let titlesChanged = false;

  for (const f of files) {
    const fileDate = f.replace(/\.csv$/, '');
    const where = `checks/${f}`;
    if (!isValidDate(fileDate)) { errors.push(`${where}: file name must be YYYY-MM-DD.csv`); continue; }
    let rows;
    try { rows = readTable(path.join(checksDir, f), CHECK_COLUMNS); } catch (e) { errors.push(e.message); continue; }
    let batchWarnings = 0;
    const seen = new Set();
    for (const r of rows) {
      const at = `${where} line ${r.__line} (${r.title || 'no title'})`;
      const v = validateCheckRow(r, { providers, fileDate });
      v.errors.forEach(e => errors.push(`${at}: ${e}`));
      v.warnings.forEach(w => warnings.push(`${at}: ${w}`));
      batchWarnings += v.warnings.length;
      if (v.errors.length) continue;

      const dupKey = [normalizeTitle(r.title), r.season, r.platform, r.region, r.monetization].join('|');
      if (seen.has(dupKey)) { errors.push(`${at}: same title, season, platform, region and monetization twice in one file`); continue; }
      seen.add(dupKey);

      // Find or register the title.
      const tmdbKey = r.tmdb_id ? `${r.tmdb_kind}:${r.tmdb_id}` : null;
      let t = (tmdbKey && byTmdb.get(tmdbKey)) || byName.get(nameKey(r.kind, r.title, r.original_language));
      if (t && tmdbKey && t.tmdb_id && `${t.tmdb_kind}:${t.tmdb_id}` !== tmdbKey) {
        errors.push(`${at}: titles.csv has ${t.wp_id} with TMDB ${t.tmdb_kind}:${t.tmdb_id}, this row says ${tmdbKey}`);
        continue;
      }
      if (!t) {
        if (!assignIds) { errors.push(`${at}: not in titles.csv yet; run with --assign-ids to register it`); continue; }
        t = { wp_id: newWpId(), kind: r.kind, title: r.title, original_language: r.original_language,
              tmdb_kind: r.tmdb_kind, tmdb_id: r.tmdb_id, created_at: r.checked_at };
        titles.push(t); byId.set(t.wp_id, t); newTitles.push(t); titlesChanged = true;
        byName.set(nameKey(t.kind, t.title, t.original_language), t);
        if (tmdbKey) byTmdb.set(tmdbKey, t);
      } else if (tmdbKey && !t.tmdb_id) {
        if (!assignIds) { errors.push(`${at}: adds TMDB ${tmdbKey} to ${t.wp_id}; run with --assign-ids to record it`); continue; }
        t.tmdb_kind = r.tmdb_kind; t.tmdb_id = r.tmdb_id; byTmdb.set(tmdbKey, t); titlesChanged = true;
      }
      if (t.kind !== r.kind) { errors.push(`${at}: kind ${r.kind} differs from titles.csv (${t.kind}) for ${t.wp_id}`); continue; }
      checks.push({ ...r, wp_id: t.wp_id, season_n: r.kind === 'series' ? +r.season : 0, batch_id: fileDate });
    }
    batches.push({ batch_id: fileDate, file_path: `catalog/checks/${f}`, git_commit: gitCommitFor(path.join(checksDir, f)), rows: rows.length, warnings: batchWarnings });
  }

  const stats = { files: files.length, checks: checks.length, titles: titles.length, newTitles: newTitles.length };
  if (errors.length || checkOnly) return { errors, warnings, stats, newTitles };

  // ---- derive tables (pure functions of the files) ----
  const ts = (r) => Date.parse(r.checked_at);
  checks.sort((a, b) => ts(a) - ts(b) || a.batch_id.localeCompare(b.batch_id) || a.__line - b.__line);

  const obs = new Map(), releases = new Map(), versions = new Map(), lists = [];
  const listPos = new Map();
  for (const c of checks) {
    const ok = [c.wp_id, c.season_n, c.region, c.platform, c.monetization, c.available_from].join('|');
    const o = obs.get(ok);
    if (!o) obs.set(ok, { c, first: c.checked_at, last: c.checked_at, latest: c });
    else { o.last = c.checked_at; o.latest = c; }

    if (c.available_from) {
    const rk = [c.wp_id, c.season_n, c.region, '', c.release_type, '', c.platform].join('|');
    const prev = releases.get(rk);
    if (prev && prev.release_date !== c.available_from) {
      warnings.push(`${c.title}: ${c.platform} date changed from ${prev.release_date} (${prev.author}) to ${c.available_from} (${c.checked_by}); keeping the later check`);
    }
    releases.set(rk, { wp_id: c.wp_id, season: c.season_n, region: c.region, release_type: c.release_type,
      release_date: c.available_from, provider_key: c.platform, evidence_url: c.evidence_url, author: c.checked_by, created_at: c.checked_at });
    }

    if (c.audio_languages) {
      for (const l of c.audio_languages.split(',').map(s => s.trim())) {
        const kind = l === c.original_language ? 'original' : 'dub';
        const vk = [c.wp_id, c.season_n, l, kind, c.region, c.platform].join('|');
        if (!versions.has(vk)) versions.set(vk, { wp_id: c.wp_id, season: c.season_n, language: l, kind, region: c.region,
          provider_key: c.platform, source: AUDIO_SOURCES[c.audio_source], evidence_url: c.evidence_url, author: c.checked_by, created_at: c.checked_at });
      }
    }
    if (c.pick === 'yes') {
      const listId = `friday-${c.batch_id}`;
      const pos = (listPos.get(listId) ?? 0) + 1; listPos.set(listId, pos);
      lists.push({ list_id: listId, wp_id: c.wp_id, season: c.season_n, position: pos, note: c.note || null, author: c.checked_by, created_at: c.checked_at });
    }
  }

  // ---- write db: build in a temp file, then replace ----
  const { DatabaseSync } = await import('node:sqlite');
  fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  const tmp = dbPath + '.tmp';
  fs.rmSync(tmp, { force: true });
  const db = new DatabaseSync(tmp);
  try {
    db.exec(fs.readFileSync(path.join(root, 'schema.sql'), 'utf8'));
    db.exec('BEGIN');
    const ins = (table, row) => {
      const cols = Object.keys(row);
      db.prepare(`INSERT INTO ${table} (${cols.join(',')}) VALUES (${cols.map(() => '?').join(',')})`).run(...cols.map(k => row[k]));
    };
    for (const p of providers.values()) {
      ins('wp_provider', { provider_key: p.provider_key, display_name: p.display_name,
        aliases: JSON.stringify(p.aliases ? p.aliases.split('|').map(s => s.trim()) : []), homepage_url: p.homepage_url,
        other_domains: JSON.stringify(p.other_domains ? p.other_domains.split('|').map(s => s.trim()) : []) });
    }
    for (const t of titles) {
      ins('wp_title', { wp_id: t.wp_id, kind: t.kind, title: t.title, original_language: t.original_language, created_at: t.created_at });
      if (t.tmdb_id) ins('wp_external_id', { wp_id: t.wp_id, scheme: t.tmdb_kind === 'movie' ? 'tmdb_movie' : 'tmdb_tv', value: t.tmdb_id, source: 'manual' });
    }
    for (const b of batches) ins('wp_check_batch', b);
    for (const { first, last, latest } of obs.values()) {
      ins('wp_availability_observation', { wp_id: latest.wp_id, season: latest.season_n, region: latest.region, provider_key: latest.platform,
        monetization: latest.monetization, available_from: latest.available_from, first_seen_at: first, last_seen_at: last,
        observed_via: 'platform_page', evidence_url: latest.evidence_url, checked_by: latest.checked_by, batch_id: latest.batch_id });
    }
    for (const r of releases.values()) ins('wp_release', r);
    for (const v of versions.values()) ins('wp_language_version', v);
    for (const l of lists) ins('wp_list', l);
    db.exec('COMMIT');
  } finally { db.close(); }
  try { fs.renameSync(tmp, dbPath); } catch (e) {
    if (e.code === 'EPERM' || e.code === 'EBUSY') throw new Error(`${dbPath} is open in another program; close it and run again`);
    throw e;
  }

  if (titlesChanged) {
    fs.writeFileSync(titlesFile, toCsv(TITLE_COLUMNS, titles));
    log(`titles.csv: ${newTitles.length} new title(s) registered`);
  }
  Object.assign(stats, { observations: obs.size, releases: releases.size, languageVersions: versions.size, listEntries: lists.length });
  return { errors, warnings, stats, newTitles };
}

// ---------- CLI ----------

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const args = new Set(process.argv.slice(2));
  const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
  const root = path.join(repo, 'catalog');
  const res = await loadCatalog({
    root, dbPath: path.join(root, 'build', 'catalog.sqlite'),
    assignIds: args.has('--assign-ids'), checkOnly: args.has('--check-only'), log: console.log,
  });
  res.warnings.forEach(w => console.log('warning: ' + w));
  res.errors.forEach(e => console.error('error: ' + e));
  console.log(JSON.stringify(res.stats));
  if (res.errors.length) { console.error(`${res.errors.length} error(s); nothing written.`); process.exit(1); }
}
