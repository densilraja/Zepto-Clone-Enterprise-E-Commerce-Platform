# Zepto frontend

React 19 + TypeScript single-page app built with Vite. See the [root README](../README.md) and
[docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md#frontend).

```bash
npm ci
npm run dev            # http://localhost:5173, proxies /api to VITE_PROXY_TARGET (default :8080)
npm run lint           # ESLint, strict type-checked + jsx-a11y
npm run typecheck
npm run test:coverage  # Vitest + Testing Library + MSW, 80% thresholds
npm run e2e            # Playwright (builds and serves the app, API mocked in the browser)
npm run build
```

Set `E2E_BASE_URL` to run the Playwright tests against a running stack instead. If Playwright's
browser download is blocked, point `PW_CHROMIUM_PATH` at an installed Chromium.
