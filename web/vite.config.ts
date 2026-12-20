import { createHash } from 'node:crypto';
import { readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { join, relative, resolve } from 'node:path';
import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig, type Plugin } from 'vite';

const pkg = JSON.parse(readFileSync(resolve(__dirname, 'package.json'), 'utf8')) as {
  version: string;
};

function collectFiles(dir: string, root: string): string[] {
  const results: string[] = [];
  for (const entry of readdirSync(dir)) {
    const fullPath = join(dir, entry);
    if (statSync(fullPath).isDirectory()) {
      results.push(...collectFiles(fullPath, root));
    } else {
      const rel = relative(root, fullPath).replace(/\\/g, '/');
      if (rel !== 'sw.js') {
        results.push(rel);
      }
    }
  }
  return results.sort();
}

/**
 * Generates a minimal, zero-dependency offline Service Worker (`dist/sw.js`).
 * - Precaches every emitted static asset using a content-hash cache key.
 * - Serves cached assets immediately for instant offline / airplane-mode launches.
 * - Updates silently in the background and activates on next app launch/reopen so
 *   an active workout is never interrupted mid-session.
 */
function generateServiceWorkerPlugin(): Plugin {
  let outDir = 'dist';
  let rootDir = process.cwd();

  return {
    name: 'generate-service-worker',
    apply: 'build',
    configResolved(config) {
      outDir = config.build.outDir;
      rootDir = config.root;
    },
    closeBundle() {
      const absOutDir = resolve(rootDir, outDir);
      const files = collectFiles(absOutDir, absOutDir);
      const hash = createHash('sha256');
      for (const file of files) {
        hash.update(file);
        hash.update(readFileSync(join(absOutDir, file)));
      }
      const cacheVersion = hash.digest('hex').slice(0, 12);
      const cacheName = `interval-timer-${cacheVersion}`;
      const precacheUrls = ['./', ...files.map((f) => `./${f}`)];

      const swSource = `// Auto-generated at build time. Zero runtime dependencies.
const CACHE_NAME = ${JSON.stringify(cacheName)};
const PRECACHE_URLS = ${JSON.stringify(precacheUrls, null, 2)};

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(PRECACHE_URLS))
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((key) => key !== CACHE_NAME).map((key) => caches.delete(key)))
    )
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;

  if (request.mode === 'navigate') {
    event.respondWith(
      caches.match('./index.html', { ignoreSearch: true }).then((cached) => {
        const networkFetch = fetch(request)
          .then((response) => {
            if (response && response.ok) {
              const copy = response.clone();
              caches.open(CACHE_NAME).then((cache) => cache.put('./index.html', copy));
            }
            return response;
          })
          .catch(() => cached);
        return cached || networkFetch;
      })
    );
    return;
  }

  event.respondWith(
    caches.match(request, { ignoreSearch: true }).then((cached) => {
      if (cached) return cached;
      return fetch(request).then((response) => {
        if (response && response.ok && response.type === 'basic') {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
        }
        return response;
      });
    })
  );
});
`;
      writeFileSync(join(absOutDir, 'sw.js'), swSource, 'utf8');
    },
  };
}

export default defineConfig({
  base: process.env.VITE_BASE || '/',
  define: {
    __APP_VERSION__: JSON.stringify(pkg.version),
  },
  plugins: [react(), tailwindcss(), generateServiceWorkerPlugin()],
  build: {
    target: 'es2022',
    sourcemap: false,
  },
});
