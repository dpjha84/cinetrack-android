# Streaming proxy

Keeps the Streaming Availability API key on a server instead of inside the app.

1. In this folder, set `FIREBASE_PROJECT_NUMBER` in `wrangler.toml`.
2. `npx wrangler deploy`
3. `npx wrangler secret put STREAMING_API_KEY` (paste a newly rotated key).
4. In GitHub: Settings > Secrets and variables > Actions > Variables or Secrets, add
   `STREAMING_PROXY_URL` with the Worker's `https://` address, then rebuild.

Requests need a Firebase App Check token, so App Check must be working in the app.
If a lookup fails, the app opens the TMDB watch page instead.

The proxy does not add quota: all users still share your API plan.
