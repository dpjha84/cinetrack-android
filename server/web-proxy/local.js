// The web version on this computer only, through the same rules as the Worker:
//   TMDB_API_KEY=... node local.js ../../web/build/dist/wasmJs/productionExecutable 8420
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, join, resolve, sep } from 'node:path';
import { gzipSync } from 'node:zlib';
import { answerTmdb } from './worker.js';

const root = resolve(process.argv[2]);
const port = Number(process.argv[3] ?? 8420);
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.jpg': 'image/jpeg', '.xml': 'text/xml' };

createServer(async (request, response) => {
  try {
    const url = new URL(request.url, `http://127.0.0.1:${port}`);
    if (url.pathname.startsWith('/tmdb/')) {
      const headers = request.headers['sec-fetch-site'] ? { 'Sec-Fetch-Site': request.headers['sec-fetch-site'] } : {};
      const answer = await answerTmdb(new Request(url, { method: request.method, headers }), process.env);
      response.writeHead(answer.status, Object.fromEntries(answer.headers));
      return response.end(Buffer.from(await answer.arrayBuffer()));
    }
    const file = join(root, decodeURIComponent(url.pathname === '/' ? '/index.html' : url.pathname));
    if (!file.startsWith(root + sep)) throw new Error('outside');
    const zipped = gzipSync(await readFile(file));
    response.writeHead(200, { 'Content-Type': types[extname(file)] ?? 'application/octet-stream', 'Content-Encoding': 'gzip', 'Cache-Control': 'no-cache' });
    response.end(zipped);
  } catch {
    response.writeHead(404).end('Not found');
  }
}).listen(port, '127.0.0.1', () => console.log(`http://127.0.0.1:${port}`));
