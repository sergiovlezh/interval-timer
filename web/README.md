# Interval Timer — Web (PWA)

Minimalist, mobile-first, installable offline-first Progressive Web App (**React 19 + TypeScript + Vite 6 + Tailwind CSS v4**) implementing [`../spec/rules.md`](../spec/rules.md) and validated against [`../spec/test-vectors.json`](../spec/test-vectors.json).

## Architecture Highlights

- **Minimal Dependencies:** Only `react` and `react-dom` at runtime — zero router, state library, icon pack, drag-and-drop library, i18n package, or Workbox runtime.
- **Zero-CDN & System Fonts:** Uses `system-ui` and `ui-monospace` (`tabular-nums`) for zero font download overhead and instant offline launch.
- **Offline-First PWA:** A build-time Vite plugin generates `dist/sw.js` with content-hashed precaching for every emitted asset. Updates download silently in the background and apply on next launch without interrupting active workouts.
- **Drift-Free Timing & Audio:** Timestamp-driven state machine backed by a dedicated Web Worker ticker (`timerWorker.ts`), `visibilitychange` catch-up, Screen Wake Lock (`keepScreenOn`), optional Vibration API, and pure-math Web Audio PCM synthesis ported 1:1 from Android's `TimerToneSynthesizer.kt`.
- **Local-First Storage:** Saved timers, routines, preferences, and language are stored locally in `localStorage` (with silent `navigator.storage.persist()`), zero accounts, zero backend.
- **Installable on Android & iOS:** Native `beforeinstallprompt` flow on Android/desktop Chromium and a 2-step **Share → Add to Home Screen** guide for iOS Safari inside **Menu → Install App** (automatically hidden when already running in `standalone` mode).

## Development (`pnpm`)

```bash
cd web
pnpm install          # Install dependencies
pnpm dev              # Start local dev server
pnpm typecheck        # Run TypeScript checks
pnpm test             # Run Vitest unit tests (including spec/test-vectors.json)
pnpm build            # Build production app + generated dist/sw.js
pnpm preview          # Preview production build locally
```

## Static Deployment

Deploy as a static site at root `/` on **Vercel**, **Cloudflare Pages**, **AWS Amplify**, or any static host:

- **Root Directory:** `web`
- **Install Command:** `pnpm install --frozen-lockfile`
- **Build Command:** `pnpm build`
- **Output Directory:** `dist`
- **Optional Base Path:** Set `VITE_BASE=/subpath/` when hosting under a subpath (defaults to `/`).
