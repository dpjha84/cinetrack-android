// node --test tools/catalog/
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { DatabaseSync } from 'node:sqlite';
import { parseCsv, toCsv, isValidDate, isValidDateTime, normalizeTitle, validateCheckRow, loadCatalog, CHECK_COLUMNS } from './load.mjs';

const repoCatalog = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..', 'catalog');
const providers = new Map([['netflix', { provider_key: 'netflix', homepage_url: 'https://www.netflix.com' }]]);

const row = (over = {}) => ({
  checked_at: '2026-12-18T15:40+05:30', checked_by: 'tester', title: 'Test Film', kind: 'movie', season: '',
  tmdb_kind: '', tmdb_id: '', original_language: 'ta', platform: 'netflix', region: 'IN', release_type: 'ott',
  available_from: '2026-12-19', audio_languages: 'ta,te', audio_source: 'page', monetization: 'flatrate',
  evidence_url: 'https://www.netflix.com/in/title/1', pick: 'yes', note: '', ...over,
});

function fixture(checks) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'catalog-'));
  fs.copyFileSync(path.join(repoCatalog, 'schema.sql'), path.join(dir, 'schema.sql'));
  fs.writeFileSync(path.join(dir, 'providers.csv'), 'provider_key,display_name,aliases,homepage_url,other_domains\nnetflix,Netflix,,https://www.netflix.com,\n');
  fs.writeFileSync(path.join(dir, 'titles.csv'), 'wp_id,kind,title,original_language,tmdb_kind,tmdb_id,created_at\n');
  fs.mkdirSync(path.join(dir, 'checks'));
  for (const [date, rows] of Object.entries(checks)) {
    fs.writeFileSync(path.join(dir, 'checks', `${date}.csv`), toCsv(CHECK_COLUMNS, rows));
  }
  return dir;
}
const dump = (file) => {
  const db = new DatabaseSync(file);
  try {
    return Object.fromEntries(['own_title', 'own_availability_observation', 'own_release', 'own_language_version', 'own_list']
      .map(t => [t, db.prepare(`SELECT * FROM ${t} ORDER BY 1,2,3`).all()]));
  } finally { db.close(); }
};

test('parseCsv handles quotes, commas, CRLF and BOM', () => {
  assert.deepEqual(parseCsv('\ufeffa,b\r\n"x, y","say ""hi"""\n'), [['a', 'b'], ['x, y', 'say "hi"']]);
});

test('dates', () => {
  assert.ok(isValidDate('2026-12-18'));
  assert.ok(!isValidDate('2026-02-30'));
  assert.ok(isValidDateTime('2026-12-18T15:40+05:30'));
  assert.ok(!isValidDateTime('2026-12-18 15:40'));
});

test('normalizeTitle folds punctuation and case', () => {
  assert.equal(normalizeTitle("Hero's  Return: Part-2"), 'hero s return part 2');
});

test('a good row passes', () => {
  const v = validateCheckRow(row(), { providers, fileDate: '2026-12-18' });
  assert.deepEqual(v, { errors: [], warnings: [] });
});

test('bad rows are rejected with reasons', () => {
  const v = validateCheckRow(row({ kind: 'series', season: 'x', platform: 'nope', evidence_url: 'http://x', tmdb_id: '5' }), { providers });
  assert.ok(v.errors.some(e => e.includes('season')));
  assert.ok(v.errors.some(e => e.includes('platform')));
  assert.ok(v.errors.some(e => e.includes('evidence_url')));
  assert.ok(v.errors.some(e => e.includes('tmdb_kind and tmdb_id')));
});

test('evidence on another site is a warning', () => {
  const v = validateCheckRow(row({ evidence_url: 'https://news.example.com/a' }), { providers });
  assert.deepEqual(v.errors, []);
  assert.ok(v.warnings.some(w => w.includes("platform's own page")));
});

test('unregistered titles fail without --assign-ids and nothing is written', async () => {
  const dir = fixture({ '2026-12-18': [row()] });
  const db = path.join(dir, 'build', 'c.sqlite');
  const res = await loadCatalog({ root: dir, dbPath: db });
  assert.equal(res.errors.length, 1);
  assert.ok(!fs.existsSync(db));
  assert.equal(fs.readFileSync(path.join(dir, 'titles.csv'), 'utf8').split('\n').length, 2);
});

test('load builds the tables, and a second run gives the same result', async () => {
  const dir = fixture({
    '2026-12-18': [row(), row({ title: 'Test Show', kind: 'series', season: '2', audio_languages: 'te', original_language: 'te', pick: '' })],
    '2026-12-25': [row({ checked_at: '2026-12-25T10:00+05:30', available_from: '2026-12-26', pick: 'no' })],
  });
  const db = path.join(dir, 'build', 'c.sqlite');
  const first = await loadCatalog({ root: dir, dbPath: db, assignIds: true });
  assert.deepEqual(first.errors, []);
  assert.equal(first.stats.newTitles, 2);
  const a = dump(db);
  assert.equal(a.own_title.length, 2);
  // Date slipped between the two checks: two observations, one release row with the later date.
  assert.equal(a.own_availability_observation.length, 3);
  const film = a.own_title.find(t => t.title === 'Test Film').wp_id;
  const rel = a.own_release.filter(r => r.wp_id === film);
  assert.equal(rel.length, 1);
  assert.equal(rel[0].release_date, '2026-12-26');
  assert.ok(first.warnings.some(w => w.includes('date changed')));
  assert.deepEqual(a.own_language_version.filter(v => v.wp_id === film).map(v => `${v.language}:${v.kind}`).sort(), ['ta:original', 'te:dub']);
  assert.equal(a.own_list.length, 1);
  assert.equal(a.own_list[0].list_id, 'friday-2026-12-18');

  const second = await loadCatalog({ root: dir, dbPath: db });
  assert.deepEqual(second.errors, []);
  assert.equal(second.stats.newTitles, 0);
  assert.deepEqual(dump(db), a);
});

test('the same TMDB id on a different title name maps to the same wp_id', async () => {
  const dir = fixture({
    '2026-12-18': [row({ tmdb_kind: 'movie', tmdb_id: '42' })],
    '2026-12-25': [row({ title: 'Test Film (Tamil)', tmdb_kind: 'movie', tmdb_id: '42', checked_at: '2026-12-25T10:00+05:30' })],
  });
  const res = await loadCatalog({ root: dir, dbPath: path.join(dir, 'c.sqlite'), assignIds: true });
  assert.deepEqual(res.errors, []);
  assert.equal(res.stats.titles, 1);
});

test('the repo catalog validates', async () => {
  const res = await loadCatalog({ root: repoCatalog, dbPath: '', checkOnly: true });
  assert.deepEqual(res.errors, []);
});

test('fields not recorded are allowed, with warnings, and store no release date', async () => {
  const r = row({ title: 'Gap Show', kind: 'series', season: '', checked_at: '2026-12-18', available_from: '', monetization: '', audio_languages: 'hi', audio_source: 'post' });
  const v = validateCheckRow(r, { providers, fileDate: '2026-12-18' });
  assert.deepEqual(v.errors, []);
  for (const w of ['season not recorded', 'no time', 'date on the platform page', 'monetization not recorded', 'channel post']) {
    assert.ok(v.warnings.some(x => x.includes(w)), w);
  }
  const dir = fixture({ '2026-12-18': [r] });
  const db = path.join(dir, 'c.sqlite');
  const res = await loadCatalog({ root: dir, dbPath: db, assignIds: true });
  assert.deepEqual(res.errors, []);
  const d = dump(db);
  assert.equal(d.own_release.length, 0);
  assert.equal(d.own_availability_observation.length, 1);
  assert.equal(d.own_language_version[0].source, 'channel_post');
});

test('audio languages need a source', () => {
  const v = validateCheckRow(row({ audio_source: '' }), { providers });
  assert.ok(v.errors.some(e => e.includes('audio_source')));
});

test('other_domains count as the platform own site; search pages warn', () => {
  const ps = new Map([['jiohotstar', { provider_key: 'jiohotstar', homepage_url: 'https://www.jiohotstar.com', other_domains: 'hotstar.com' }]]);
  const ok = validateCheckRow(row({ platform: 'jiohotstar', evidence_url: 'https://www.hotstar.com/in/movies/x/1' }), { providers: ps });
  assert.deepEqual(ok.warnings, []);
  const search = validateCheckRow(row({ platform: 'jiohotstar', evidence_url: 'https://www.hotstar.com/in/explore?search_query=x' }), { providers: ps });
  assert.ok(search.warnings.some(w => w.includes('search page')));
});
