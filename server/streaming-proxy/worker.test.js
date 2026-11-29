import { test } from 'node:test';
import assert from 'node:assert/strict';
import { handle } from './worker.js';

const algorithm = { name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' };
const pair = await crypto.subtle.generateKey(algorithm, true, ['sign', 'verify']);
const jwk = { ...(await crypto.subtle.exportKey('jwk', pair.publicKey)), kid: 'k1' };
const env = { FIREBASE_PROJECT_NUMBER: '123', STREAMING_API_KEY: 'secret-key' };
const b64 = (v) => Buffer.from(v).toString('base64url');

async function token(overrides = {}) {
  const head = b64(JSON.stringify({ alg: 'RS256', typ: 'JWT', kid: 'k1' }));
  const body = b64(JSON.stringify({
    iss: 'https://firebaseappcheck.googleapis.com/123',
    aud: ['projects/123'],
    exp: Date.now() / 1000 + 600,
    ...overrides,
  }));
  const signature = await crypto.subtle.sign(algorithm.name, pair.privateKey, Buffer.from(`${head}.${body}`));
  return `${head}.${body}.${b64(signature)}`;
}

const calls = [];
const fetcher = async (url, init) => {
  if (url.endsWith('/jwks')) return Response.json({ keys: [jwk] });
  calls.push({ url, init });
  return Response.json({ ok: true });
};
const get = (path, appCheck) =>
  handle(new Request(`https://proxy.test${path}`, { headers: appCheck ? { 'X-Firebase-AppCheck': appCheck } : {} }), env, fetcher);

test('forwards a valid lookup with the key and without extra parameters', async () => {
  const response = await get('/v4/shows/tv/42?country=in&series_granularity=episode&extra=1', await token());
  assert.equal(response.status, 200);
  assert.equal(calls.at(-1).url, 'https://api.movieofthenight.com/v4/shows/tv/42?country=in&series_granularity=episode');
  assert.equal(calls.at(-1).init.headers['X-API-Key'], 'secret-key');
});

test('rejects missing, expired, foreign and tampered tokens', async () => {
  const before = calls.length;
  const good = await token();
  const [head, , signature] = good.split('.');
  const forged = `${head}.${(await token({ sub: 'x' })).split('.')[1]}.${signature}`;
  for (const bad of [undefined, 'junk', await token({ exp: 1 }), await token({ aud: ['projects/999'] }), forged]) {
    assert.equal((await get('/v4/shows/movie/1?country=us', bad)).status, 401);
  }
  assert.equal(calls.length, before);
});

test('rejects anything other than the one lookup', async () => {
  for (const path of ['/v4/countries', '/v4/shows/search/filters?country=us', '/v4/shows/movie/1?country=usa']) {
    assert.equal((await get(path, await token())).status, 404);
  }
});
