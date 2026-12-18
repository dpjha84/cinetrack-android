#!/usr/bin/env node
// Imports Indian-language films and series from Wikidata (structured data is CC0:
// https://www.wikidata.org/wiki/Wikidata:Licensing) into catalog/build/wikidata.json.
//
//   node tools/catalog/wikidata.mjs            all nine languages
//   node tools/catalog/wikidata.mjs ta ml      only these
//
// Read-only queries to the public endpoint, a few seconds apart. Nothing from TMDB is used:
// the TMDB IDs are Wikidata's own properties (P4947 movie, P4983 TV series).

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ENDPOINT = 'https://query.wikidata.org/sparql';
const UA = 'WatchPilotCatalogImport/0.1 (catalog import script)';
export const LANGUAGES = { ta: 'Q5885', hi: 'Q1568', te: 'Q8097', ml: 'Q36236', kn: 'Q33673', bn: 'Q9610', mr: 'Q1571', pa: 'Q58635', gu: 'Q5137' };
const KINDS = { movie: { cls: 'Q11424', tmdb: 'P4947' }, series: { cls: 'Q5398426', tmdb: 'P4983' } };
const sleep = ms => new Promise(r => setTimeout(r, ms));

async function sparql(query, attempt = 1) {
  const res = await fetch(ENDPOINT, {
    method: 'POST',
    headers: { 'User-Agent': UA, Accept: 'application/sparql-results+json', 'Content-Type': 'application/x-www-form-urlencoded' },
    body: 'query=' + encodeURIComponent(query),
  });
  if ((res.status === 429 || res.status >= 500) && attempt < 5) {
    const wait = (+res.headers.get('retry-after') || 2 ** attempt) * 1000;
    console.error(`  HTTP ${res.status}, retrying in ${wait / 1000}s`);
    await sleep(wait);
    return sparql(query, attempt + 1);
  }
  if (!res.ok) throw new Error(`Wikidata HTTP ${res.status}: ${(await res.text()).slice(0, 300)}`);
  await sleep(1500);
  return (await res.json()).results.bindings;
}
const qid = uri => uri.slice(uri.lastIndexOf('/') + 1);

async function importKind(lang, kind) {
  const { cls, tmdb } = KINDS[kind];
  const L = LANGUAGES[lang];
  const base = await sparql(`
    SELECT ?f ?tmdb ?imdb ?en ?native (MIN(?d) AS ?date) (MAX(?dur) AS ?minutes) (MAX(?ns) AS ?seasons) (MAX(?ne) AS ?episodes) WHERE {
      ?f wdt:P31 wd:${cls}; wdt:P364 wd:${L}; wdt:${tmdb} ?tmdb.
      OPTIONAL { ?f wdt:P345 ?imdb }
      OPTIONAL { ?f rdfs:label ?en FILTER(lang(?en) = "en") }
      OPTIONAL { ?f rdfs:label ?native FILTER(lang(?native) = "${lang}") }
      OPTIONAL { ?f p:P577/psv:P577 [ wikibase:timeValue ?d; wikibase:timePrecision ?prec ] FILTER(?prec >= 9) }
      OPTIONAL { ?f p:P2047/psv:P2047 [ wikibase:quantityAmount ?dur; wikibase:quantityUnit wd:Q7727 ] }
      OPTIONAL { ?f wdt:P2437 ?ns } OPTIONAL { ?f wdt:P1113 ?ne }
    } GROUP BY ?f ?tmdb ?imdb ?en ?native`);
  const items = new Map();
  for (const b of base) {
    const id = qid(b.f.value);
    if (items.has(id)) continue;   // several TMDB/IMDb ids on one item: keep the first
    items.set(id, {
      wikidata: id, kind, original_language: lang,
      tmdb_id: b.tmdb.value, imdb_id: b.imdb?.value ?? null,
      title: b.en?.value ?? b.native?.value ?? null, native_title: b.native?.value ?? null,
      release_date: b.date ? b.date.value.slice(0, 10) : null,
      release_precision: null, runtime_min: b.minutes ? Math.round(+b.minutes.value) : null,
      seasons: b.seasons ? +b.seasons.value : null, episodes: b.episodes ? +b.episodes.value : null,
      genres: [], directors: [], cast: [],
    });
  }
  // Date precision: year-only dates (precision 9) shouldn't show a fake day.
  const prec = await sparql(`
    SELECT ?f (MAX(?prec) AS ?p) WHERE { ?f wdt:P31 wd:${cls}; wdt:P364 wd:${L}; wdt:${tmdb} ?t; p:P577/psv:P577/wikibase:timePrecision ?prec } GROUP BY ?f`);
  for (const b of prec) { const it = items.get(qid(b.f.value)); if (it) it.release_precision = +b.p.value >= 11 ? 'day' : +b.p.value === 10 ? 'month' : 'year'; }

  for (const [prop, field] of [['P136', 'genres'], ['P57', 'directors'], ['P161', 'cast']]) {
    const rows = await sparql(`
      SELECT ?f ?o ?ol WHERE { ?f wdt:P31 wd:${cls}; wdt:P364 wd:${L}; wdt:${tmdb} ?t; wdt:${prop} ?o.
        OPTIONAL { ?o rdfs:label ?ol FILTER(lang(?ol) = "en") } }`);
    for (const b of rows) {
      const it = items.get(qid(b.f.value));
      const name = b.ol?.value;
      if (it && name && !it[field].includes(name)) it[field].push(name);
    }
  }
  return [...items.values()];
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const want = process.argv.slice(2).length ? process.argv.slice(2) : Object.keys(LANGUAGES);
  const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
  const out = path.join(repo, 'catalog', 'build', 'wikidata.json');
  const prev = fs.existsSync(out) ? JSON.parse(fs.readFileSync(out, 'utf8')) : { titles: [] };
  let titles = prev.titles.filter(t => !want.includes(t.original_language));
  for (const lang of want) {
    for (const kind of Object.keys(KINDS)) {
      const got = await importKind(lang, kind);
      console.log(`${lang} ${kind}: ${got.length}`);
      titles.push(...got);
    }
  }
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, JSON.stringify({ source: 'wikidata', license: 'CC0-1.0', fetched_at: new Date().toISOString(), titles }));
  console.log(`wrote ${titles.length} titles to ${path.relative(repo, out)}`);
}
