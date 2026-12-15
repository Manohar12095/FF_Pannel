#!/usr/bin/env node
/**
 * Dev helper: serve the built APK folder over HTTP so a phone on the same network can download it.
 *
 *   node scripts/serveApk.mjs ["C:\path\to\APK folder"] [port]
 *
 * Prints the URLs to open in the phone browser. Ctrl+C to stop. Not part of the product.
 */
import { createServer } from 'node:http';
import { createReadStream } from 'node:fs';
import { readdir, stat } from 'node:fs/promises';
import { networkInterfaces } from 'node:os';
import { join, normalize, resolve } from 'node:path';

const dir = resolve(process.argv[2] ?? '.');
const port = Number(process.argv[3] ?? process.env.APK_PORT ?? 8899);

const MIME = { '.apk': 'application/vnd.android.package-archive' };

function html(body) {
  return `<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
<body style="background:#0b0610;color:#e8dcff;font:16px system-ui;padding:24px">
<h1 style="font-size:1.2rem">DRIP CLIENT — APK download</h1>${body}</body>`;
}

const server = createServer(async (req, res) => {
  try {
    const url = new URL(req.url ?? '/', 'http://localhost');
    const name = decodeURIComponent(url.pathname).replace(/^\/+/, '');
    if (name === '' || name === '/') {
      const files = (await readdir(dir)).filter((f) => !f.startsWith('.'));
      const rows = [];
      for (const f of files) {
        const info = await stat(join(dir, f));
        if (!info.isFile()) continue;
        rows.push(
          `<li style="margin:8px 0"><a style="color:#b98bff" href="/${encodeURIComponent(f)}">${f}</a>` +
            ` <span style="opacity:.6">${(info.size / 1024 / 1024).toFixed(2)} MB</span></li>`,
        );
      }
      res.writeHead(200, { 'content-type': 'text/html; charset=utf-8' });
      res.end(html(`<ul style="line-height:1.6">${rows.join('') || '<li>(no files)</li>'}</ul>`));
      return;
    }

    const target = normalize(join(dir, name));
    if (!target.startsWith(dir)) {
      res.writeHead(403).end('forbidden');
      return;
    }
    const info = await stat(target);
    if (!info.isFile()) {
      res.writeHead(404).end('not found');
      return;
    }
    const ext = target.slice(target.lastIndexOf('.')).toLowerCase();
    res.writeHead(200, {
      'content-type': MIME[ext] ?? 'application/octet-stream',
      'content-length': String(info.size),
      'content-disposition': `attachment; filename="${name}"`,
    });
    createReadStream(target).pipe(res);
  } catch {
    res.writeHead(404).end('not found');
  }
});

server.listen(port, '0.0.0.0', () => {
  console.log(`serving ${dir} on port ${port}`);
  console.log(`  this PC : http://127.0.0.1:${port}/`);
  for (const list of Object.values(networkInterfaces())) {
    for (const net of list ?? []) {
      if (net.family !== 'IPv4' || net.internal) continue;
      console.log(`  phone   : http://${net.address}:${port}/`);
    }
  }
});
