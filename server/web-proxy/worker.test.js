import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { answerTmdb } from './worker.js';

const env = { TMDB_API_KEY: 'secret-key' };
let calls = [];
const fetcher = async (url) => { calls.push(url); return Response.json({ ok: true }); };
const ask = (path, init, e = env, f = fetcher) => answerTmdb(new Request(`https://web.test${path}`, init), e, f);

test('adds the key and drops parameters it does not know', async () => {
  calls = [];
  const answer = await ask('/tmdb/discover/movie?with_genres=18&api_key=mine&page=2&callback=x');
  assert.equal(answer.status, 200);
  assert.deepEqual(calls, ['https://api.themoviedb.org/3/discover/movie?page=2&with_genres=18&api_key=secret-key']);
});

test('the same question in another order is the same address', async () => {
  calls = [];
  await ask('/tmdb/search/multi?query=a&page=1');
  await ask('/tmdb/search/multi?page=1&query=a');
  assert.equal(calls[0], calls[1]);
});

test('refuses other paths, methods and sites', async () => {
  calls = [];
  for (const path of ['/tmdb/account', '/tmdb/movie/1/rating', '/tmdb/movie/../account', '/tmdb/movie/1%2Faccount', '/tmdb/', '/tmdb//movie/1']) {
    assert.equal((await ask(path)).status, 404, path);
  }
  assert.equal((await ask('/tmdb/movie/1', { method: 'POST' })).status, 404);
  assert.equal((await ask('/tmdb/movie/1', { headers: { 'Sec-Fetch-Site': 'cross-site' } })).status, 403);
  assert.equal(calls.length, 0);
});

test('says so without a key, and never repeats the key', async () => {
  assert.equal((await ask('/tmdb/movie/1', {}, {})).status, 503);
  const broken = await ask('/tmdb/movie/1', {}, env, async (url) => { throw new Error(url); });
  assert.equal(broken.status, 502);
  assert.ok(!(await broken.text()).includes('secret-key'));
});

test('a dropped connection is tried again', async () => {
  let tries = 0;
  const answer = await ask('/tmdb/movie/1', {}, env, async () => { if (++tries < 3) throw new Error('reset'); return Response.json({}); });
  assert.deepEqual([answer.status, tries], [200, 3]);
});

test('a failure is not kept by browsers', async () => {
  const busy = await ask('/tmdb/movie/1', {}, env, async () => new Response('{}', { status: 429 }));
  assert.equal(busy.headers.get('Cache-Control'), 'no-store');
});

test('every parameter the web app sends gets through', async () => {
  const source = readFileSync(new URL('../../web/src/wasmJsMain/kotlin/com/example/web/WebTmdbApi.kt', import.meta.url), 'utf8');
  const names = [...new Set([...source.matchAll(/"([a-z_.]+)" to /g)].map((m) => m[1]))];
  assert.ok(names.length > 15);
  for (const name of names) {
    calls = [];
    await ask(`/tmdb/movie/1?${name}=1`);
    assert.ok(new URL(calls[0]).searchParams.has(name), name);
  }
});

test('every path the web app asks for gets through', async () => {
  const source = readFileSync(new URL('../../web/src/wasmJsMain/kotlin/com/example/web/WebTmdbApi.kt', import.meta.url), 'utf8');
  const paths = [...source.matchAll(/ get\("([^"]+)"/g)].map((m) => m[1].replace(/\$\w+/g, '12'));
  assert.ok(paths.length > 25);
  for (const path of paths) assert.equal((await ask(`/tmdb/${path}`)).status, 200, path);
});
