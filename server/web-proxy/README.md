# Web version

Serves the web pages and asks TMDB on their behalf, so the TMDB key never reaches a browser.

On this computer only:

1. `gradlew :web:wasmJsBrowserDistribution`
2. In this folder, with `TMDB_API_KEY` set in the environment:
   `node local.js ../../web/build/dist/wasmJs/productionExecutable`
3. Open http://127.0.0.1:8420

Tests: `node --test`

Before putting it on a public address, check TMDB's terms of use, give it a TMDB key of its own (not the one
inside the Android app), and add a rate limit for `/tmdb/*` in
Cloudflare: the pages have no sign-in, so the path rules alone don't stop someone from asking a lot.
