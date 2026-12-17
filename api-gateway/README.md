# api-gateway

The only public backend entry point. It does cross-cutting work and **no business
logic**: it doesn't know what a quote is, and it never sees the vendor API key.

| Concern | Where |
|---|---|
| `POST /api/v1/quotes` → quote-service `POST /v1/quotes` (allow-list, body forwarded byte for byte, 12 s timeout) | `src/routes/quote.routes.ts` |
| Correlation id: created or kept, forwarded, echoed | `src/middleware/correlation-id.ts` |
| Security headers (`helmet`), CORS allow-list, 4 KB body limit, per-IP rate limit | `src/app.ts`, `src/middleware/` |
| Gateway errors as Problem Details, same shape as quote-service | `src/lib/problem.ts`, `src/middleware/errors.ts` |
| `/health` (liveness) and `/ready` (quote-service reachable) | `src/routes/health.routes.ts` |
| Env config validated with zod at startup | `src/config/env.ts` |
| JSON logs with credentials and cookies redacted | `src/lib/logger.ts` |

## Errors the gateway answers itself

Anything quote-service returns, including its own errors, passes through unchanged.

| Status | `code` | When |
|---|---|---|
| 404 | `NOT_FOUND` | Route isn't on the allow-list |
| 413 | `PAYLOAD_TOO_LARGE` | Body over `BODY_LIMIT` (quote-service is never called) |
| 429 | `RATE_LIMITED` | Over `RATE_LIMIT_MAX` per `RATE_LIMIT_WINDOW_MS`, with `Retry-After` |
| 502 | `UPSTREAM_UNAVAILABLE` | quote-service unreachable or dropped the connection |
| 504 | `UPSTREAM_TIMEOUT` | quote-service didn't answer within `UPSTREAM_TIMEOUT_MS` |

## Configuration

| Variable | Default |
|---|---|
| `PORT` | `8080` |
| `QUOTE_SERVICE_URL` | `http://localhost:8081` |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` |
| `UPSTREAM_TIMEOUT_MS` | `12000` |
| `RATE_LIMIT_WINDOW_MS` / `RATE_LIMIT_MAX` | `60000` / `30` |
| `BODY_LIMIT` | `4kb` |
| `TRUST_PROXY_HOPS` | `0` (set to the number of proxies in front, so rate limiting sees real client IPs) |
| `LOG_LEVEL` | `info` |

## Run and test

Node 26 LTS (see `.nvmrc`; Node 24 and 22.15+ also work).

```bash
cd api-gateway
npm ci
npm run dev          # tsx watch, port 8080
npm test             # Vitest + Supertest against a stub quote-service
npm run typecheck
npm run build && npm start
```

## Decisions

- **Body is read raw and re-sent as-is**, not parsed: `JSON.parse` then `JSON.stringify`
  would turn `250000.00` into `250000` before it reaches a service that handles money.
- **502 vs 504:** the proxy's timeout and a crashed upstream raise the same socket error, so
  the gateway records when its own timeout fired to return the right status.
- **TypeScript 7 + Vitest:** `ts-jest` doesn't support TypeScript 7 yet; Vitest doesn't
  depend on the compiler API.
- **Install scripts denied** (`allowScripts` in `package.json`): esbuild's postinstall only
  verifies a binary that's already present, and fsevents is an optional macOS watcher.
