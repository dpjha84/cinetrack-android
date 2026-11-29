// Cloudflare Worker that keeps the Streaming Availability API key off the phone.
// It forwards only the one lookup the app makes, and only for requests carrying a valid
// Firebase App Check token.

const UPSTREAM = 'https://api.movieofthenight.com';
const JWKS_URL = 'https://firebaseappcheck.googleapis.com/v1/jwks';
const PATH = /^\/v4\/shows\/(movie|tv)\/\d{1,10}$/;

let jwksCache = { keys: [], expires: 0 };

const decode = (part) =>
  Uint8Array.from(atob(part.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));
const decodeJson = (part) => JSON.parse(new TextDecoder().decode(decode(part)));

async function publicKeys(fetcher) {
  if (Date.now() > jwksCache.expires) {
    const response = await fetcher(JWKS_URL);
    if (!response.ok) throw new Error('JWKS unavailable');
    jwksCache = { keys: (await response.json()).keys, expires: Date.now() + 6 * 3600 * 1000 };
  }
  return jwksCache.keys;
}

export async function verifyAppCheck(token, env, fetcher = fetch) {
  try {
    const [head, body, signature] = token.split('.');
    const header = decodeJson(head);
    const claims = decodeJson(body);
    const project = env.FIREBASE_PROJECT_NUMBER;
    if (!project || header.alg !== 'RS256' || header.typ !== 'JWT') return false;
    if (claims.iss !== `https://firebaseappcheck.googleapis.com/${project}`) return false;
    if (![].concat(claims.aud).includes(`projects/${project}`)) return false;
    if (!(claims.exp > Date.now() / 1000)) return false;
    if (env.FIREBASE_APP_ID && claims.sub !== env.FIREBASE_APP_ID) return false;

    const jwk = (await publicKeys(fetcher)).find((k) => k.kid === header.kid);
    if (!jwk) return false;
    const algorithm = { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' };
    const key = await crypto.subtle.importKey('jwk', jwk, algorithm, false, ['verify']);
    return await crypto.subtle.verify(
      algorithm,
      key,
      decode(signature),
      new TextEncoder().encode(`${head}.${body}`),
    );
  } catch {
    return false;
  }
}

export async function handle(request, env, fetcher = fetch) {
  const url = new URL(request.url);
  const country = url.searchParams.get('country') ?? '';
  const granularity = url.searchParams.get('series_granularity') ?? 'show';
  if (
    request.method !== 'GET' ||
    !PATH.test(url.pathname) ||
    !/^[a-z]{2}$/.test(country) ||
    !['show', 'episode'].includes(granularity)
  ) {
    return new Response('Not found', { status: 404 });
  }
  const token = request.headers.get('X-Firebase-AppCheck') ?? '';
  if (!(await verifyAppCheck(token, env, fetcher))) {
    return new Response('Unauthorized', { status: 401 });
  }

  // Rebuilt from validated values, so extra query parameters never reach the paid API.
  const target = `${UPSTREAM}${url.pathname}?country=${country}&series_granularity=${granularity}`;
  const upstream = await fetcher(target, {
    headers: { 'X-API-Key': env.STREAMING_API_KEY },
    // Edge caching saves quota when the Worker runs on your own domain.
    cf: { cacheEverything: true, cacheTtlByStatus: { '200-299': 86400, 404: 3600 } },
  });
  return new Response(upstream.body, {
    status: upstream.status,
    headers: { 'Content-Type': upstream.headers.get('Content-Type') ?? 'application/json' },
  });
}

export default { fetch: (request, env) => handle(request, env) };
