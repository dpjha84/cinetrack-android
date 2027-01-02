// Cloudflare Worker for the web version. It serves the built pages and answers /tmdb/... by asking TMDB
// with the key, which stays here: whatever a page holds, anyone can read.
// It is not an open door to TMDB: only the questions the pages ask get through.

const UPSTREAM = 'https://api.themoviedb.org/3';
const id = '\\d{1,10}';
const PATHS = new RegExp(`^/tmdb(/(?:${[
  'trending/all/(?:day|week)',
  '(?:movie|tv|person)/popular',
  '(?:movie|tv)/top_rated',
  'movie/(?:now_playing|upcoming)',
  'tv/(?:on_the_air|airing_today)',
  'search/(?:multi|person)',
  'discover/(?:movie|tv)',
  'watch/providers/(?:movie|tv)',
  `(?:movie|tv|person)/${id}`,
  `(?:movie|tv)/${id}/(?:watch/providers|videos|recommendations|reviews|images)`,
  `tv/${id}/season/\\d{1,4}`,
].join('|')}))$`);

const PARAMETERS = new Set([
  'language', 'region', 'page', 'query', 'append_to_response', 'watch_region', 'include_image_language',
  'include_video_language', 'sort_by',
  'with_origin_country', 'with_original_language', 'with_genres', 'without_genres', 'with_keywords',
  'with_people', 'with_cast', 'with_crew', 'with_type', 'with_watch_providers', 'with_watch_monetization_types',
  'with_runtime.lte', 'vote_count.gte', 'vote_average.gte',
  'primary_release_date.gte', 'primary_release_date.lte', 'first_air_date.gte', 'first_air_date.lte',
  'air_date.gte', 'air_date.lte',
]);

const plain = (text, status) =>
  new Response(text, { status, headers: { 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' } });

export async function answerTmdb(request, env, fetcher = fetch) {
  const url = new URL(request.url);
  const path = PATHS.exec(url.pathname)?.[1];
  if (request.method !== 'GET' || !path) return plain('Not found', 404);
  // A page on another site asking from a visitor's browser says where it comes from.
  const site = request.headers.get('Sec-Fetch-Site');
  if (site && site !== 'same-origin') return plain('Forbidden', 403);
  if (!env.TMDB_API_KEY) return plain('The TMDB key is not set', 503);

  // Rebuilt in a fixed order, so the same question is the same cache entry.
  const query = [...url.searchParams]
    .filter(([name, value]) => PARAMETERS.has(name) && value.length <= 300)
    .sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0));
  const target = `${UPSTREAM}${path}?${new URLSearchParams([...query, ['api_key', env.TMDB_API_KEY]])}`;
  let upstream;
  // A dropped connection says nothing about the question, so it is asked again, twice at most.
  for (const wait of [200, 600, null]) {
    try {
      upstream = await fetcher(target, { cf: { cacheEverything: true, cacheTtlByStatus: { '200-299': 3600, 404: 600 } } });
      break;
    } catch {
      if (wait === null) return plain('TMDB could not be reached', 502); // The error could name the address, key and all.
      await new Promise((done) => setTimeout(done, wait));
    }
  }
  const good = upstream.ok || upstream.status === 404;
  return new Response(upstream.body, {
    status: upstream.status,
    headers: {
      'Content-Type': 'application/json',
      'Cache-Control': good ? 'public, max-age=3600' : 'no-store',
      'X-Content-Type-Options': 'nosniff',
    },
  });
}

export default {
  fetch: (request, env) =>
    new URL(request.url).pathname.startsWith('/tmdb/') ? answerTmdb(request, env) : env.ASSETS.fetch(request),
};
