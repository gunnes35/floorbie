// Floorbie service worker: keeps the app usable without internet.
// Change VERSION whenever the app files change, so phones pick up the new version.
const VERSION = 'floorbie-v10';
const FILES = [
  './',
  './index.html',
  './manifest.json',
  './privacy.html',
  './fonts/fonts.css',
  './fonts/files/schibsted-grotesk-latin-400-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-500-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-700-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-800-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-ext-400-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-ext-500-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-ext-700-normal.woff2',
  './fonts/files/schibsted-grotesk-latin-ext-800-normal.woff2',
  './icons/icon-192.png',
  './icons/icon-512.png',
  './icons/maskable-192.png',
  './icons/maskable-512.png',
  './icons/apple-touch-icon.png',
  './icons/favicon-48.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(VERSION).then((c) => c.addAll(FILES)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== VERSION).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

// Pages: try the network first so updates arrive quickly; fall back to the saved copy offline.
// Other files: answer from the saved copy, and refresh it in the background.
self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET' || new URL(req.url).origin !== self.location.origin) return;

  if (req.mode === 'navigate') {
    event.respondWith(
      fetch(req)
        .then((res) => {
          const copy = res.clone();
          caches.open(VERSION).then((c) => c.put(req, copy));
          return res;
        })
        .catch(() => caches.match(req).then((r) => r || caches.match('./index.html')))
    );
    return;
  }

  event.respondWith(
    caches.match(req).then((cached) => {
      const net = fetch(req)
        .then((res) => {
          if (res && res.ok) {
            const copy = res.clone();
            caches.open(VERSION).then((c) => c.put(req, copy));
          }
          return res;
        })
        .catch(() => cached);
      return cached || net;
    })
  );
});
