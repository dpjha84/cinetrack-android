#!/usr/bin/env node
// Builds the WatchPilot catalog file the app reads (POC): app/src/main/assets/wp_catalog.json
//
//   node tools/catalog/wikidata.mjs          (first: imports catalog/build/wikidata.json)
//   node tools/catalog/build-app-asset.mjs
//
// Inputs: Wikidata titles (CC0) + our Friday checks (catalog/checks/*.csv, platform pages).
// No TMDB data: TMDB IDs come from Wikidata's own properties and are used only as keys.

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseCsv, normalizeTitle } from './load.mjs';

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
const OUT = path.join(repo, 'app', 'src', 'main', 'assets', 'wp_catalog.json');

/** IDs for titles we know only from our checks (not in Wikidata with a TMDB link). Far above TMDB's range. */
export const WP_ONLY_ID_BASE = 900_000_000;

// TMDB's published genre ID numbers, so the app's existing genre filters work. Names are ours.
export const GENRES = {
  28: 'Action', 12: 'Adventure', 16: 'Animation', 35: 'Comedy', 80: 'Crime', 99: 'Documentary', 18: 'Drama',
  10751: 'Family', 14: 'Fantasy', 36: 'History', 27: 'Horror', 10402: 'Music', 9648: 'Mystery', 10749: 'Romance',
  878: 'Science Fiction', 53: 'Thriller', 10752: 'War', 37: 'Western',
  10759: 'Action & Adventure', 10765: 'Sci-Fi & Fantasy', 10768: 'War & Politics', 10762: 'Kids',
};
const RULES = [
  [/action/, 28, 10759], [/adventure/, 12, 10759], [/anim/, 16, 16], [/comed|comic/, 35, 35], [/crime|gangster|heist/, 80, 80],
  [/documentar/, 99, 99], [/drama|melodrama/, 18, 18], [/famil|children/, 10751, 10751], [/fantas|mytholog|supernatural/, 14, 10765],
  [/histor|biograph|period|epic/, 36, 18], [/horror/, 27, 9648], [/music|dance/, 10402, 18], [/myster|detective|whodunit/, 9648, 9648],
  [/roman|love/, 10749, 18], [/science fiction|sci-fi/, 878, 10765], [/thriller|suspense/, 53, 9648], [/\bwar\b/, 10752, 10768],
  [/western/, 37, 37],
];
export function genreIds(labels, kind) {
  const ids = new Set();
  for (const l of labels) {
    const s = l.toLowerCase();
    for (const [re, movie, tv] of RULES) if (re.test(s)) ids.add(kind === 'series' ? tv : movie);
  }
  return [...ids];
}
function dateFor(t) {
  if (!t.release_date) return null;
  if (t.release_precision === 'year') return t.release_date.slice(0, 4);
  if (t.release_precision === 'month') return t.release_date.slice(0, 7);
  return t.release_date;
}

export function buildAsset({ wikidata, checks, providers, now = new Date().toISOString() }) {
  const titles = [];
  const byKey = new Map();          // kind|tmdb_id -> title
  const byName = new Map();         // kind|lang|normalized title -> [titles]
  for (const w of wikidata.titles) {
    if (!w.title) continue;
    const kind = w.kind === 'series' ? 't' : 'm';
    const key = `${kind}|${w.tmdb_id}`;
    if (byKey.has(key)) continue;
    const t = {
      id: +w.tmdb_id, k: kind, l: w.original_language, t: w.title,
      ...(w.native_title && w.native_title !== w.title ? { nt: w.native_title } : {}),
      ...(dateFor(w) ? { d: dateFor(w) } : {}),
      ...(w.runtime_min ? { r: w.runtime_min } : {}),
      ...(w.genres.length ? { g: genreIds(w.genres, w.kind) } : {}),
      ...(w.directors.length ? { dr: w.directors.slice(0, 3) } : {}),
      ...(w.cast.length ? { c: w.cast.slice(0, 12) } : {}),
      ...(w.seasons ? { s: w.seasons } : {}), ...(w.episodes ? { e: w.episodes } : {}),
      ...(w.imdb_id ? { im: w.imdb_id } : {}),
      q: w.wikidata,
    };
    if (t.g && !t.g.length) delete t.g;
    titles.push(t); byKey.set(key, t);
    for (const n of [w.title, w.native_title].filter(Boolean)) {
      const nk = `${kind}|${t.l}|${normalizeTitle(n)}`;
      byName.set(nk, [...(byName.get(nk) ?? []), t]);
    }
  }

  // Our checks: link to a Wikidata title, or add as a title only we know.
  const report = { linked: [], ours_only: [] };
  let nextOwn = WP_ONLY_ID_BASE + 1;
  for (const c of checks) {
    const kind = c.kind === 'series' ? 't' : 'm';
    let t = c.tmdb_id ? byKey.get(`${kind}|${c.tmdb_id}`) : null;
    if (!t) {
      const candidates = (byName.get(`${kind}|${c.original_language}|${normalizeTitle(c.title)}`) ?? [])
        .filter(x => x.d && x.d.slice(0, 4) >= String(+c.checked_at.slice(0, 4) - 1));   // only recent namesakes
      if (candidates.length === 1) t = candidates[0];
    }
    if (t) report.linked.push(`${c.title} -> ${t.id} (${t.q})`);
    else {
      t = { id: nextOwn++, k: kind, l: c.original_language, t: c.title, own: true };
      titles.push(t); byKey.set(`${kind}|${t.id}`, t);
      report.ours_only.push(`${c.title} -> ${t.id}`);
    }
    const seen = c.checked_at.slice(0, 10);
    t.seen = t.seen && t.seen < seen ? t.seen : seen;
    t.w = [...(t.w ?? []), {
      p: c.platform, r: c.region, m: c.monetization || '', u: c.evidence_url, f: c.available_from || '',
      ...(c.season ? { sn: +c.season } : {}),
    }];
    if (c.audio_languages) {
      const dubs = c.audio_languages.split(',').map(s => s.trim()).filter(l => l !== c.original_language);
      t.dub = [...new Set([...(t.dub ?? []), ...dubs])];
    }
  }

  return {
    asset: {
      v: 1, generated_at: now, wikidata_fetched_at: wikidata.fetched_at,
      sources: ['Wikidata (CC0)', 'WatchPilot platform-page checks'],
      genres: GENRES,
      providers: providers.map(p => ({ k: p.provider_key, n: p.display_name, a: p.aliases ? p.aliases.split('|') : [] })),
      titles,
    },
    report,
  };
}

function readCsv(file) {
  const [h, ...rows] = parseCsv(fs.readFileSync(file, 'utf8'));
  return rows.map(r => Object.fromEntries(h.map((k, i) => [k.trim(), (r[i] ?? '').trim()])));
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const wikidata = JSON.parse(fs.readFileSync(path.join(repo, 'catalog', 'build', 'wikidata.json'), 'utf8'));
  const dir = path.join(repo, 'catalog', 'checks');
  const checks = fs.existsSync(dir) ? fs.readdirSync(dir).filter(f => f.endsWith('.csv')).sort().flatMap(f => readCsv(path.join(dir, f))) : [];
  const providers = readCsv(path.join(repo, 'catalog', 'providers.csv'));
  const { asset, report } = buildAsset({ wikidata, checks, providers });
  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.writeFileSync(OUT, JSON.stringify(asset));
  const byLang = {};
  for (const t of asset.titles) byLang[t.l] = (byLang[t.l] ?? 0) + 1;
  console.log(`wrote ${asset.titles.length} titles (${(fs.statSync(OUT).size / 1e6).toFixed(1)} MB) to ${path.relative(repo, OUT)}`);
  console.log('by language:', JSON.stringify(byLang));
  console.log('checks linked to Wikidata:', report.linked.length ? '\n  ' + report.linked.join('\n  ') : 'none');
  console.log('checks only we know:', report.ours_only.length ? '\n  ' + report.ours_only.join('\n  ') : 'none');
}
