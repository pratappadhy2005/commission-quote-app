# Commission Quote App

[![CI](https://github.com/pratappadhy2005/commission-quote-app/actions/workflows/ci.yml/badge.svg)](https://github.com/pratappadhy2005/commission-quote-app/actions/workflows/ci.yml)

Staff enter loan details and get a commission quote from a third-party vendor API.
The vendor API isn't available yet, so this repo also contains a mock of it, built
against the agreed contract, including its `api-key` authentication and random failures.

| | |
|---|---|
| **Stack** | React 19 + TypeScript · Node.js 26 gateway (Express 5) · Spring Boot 4 on Java 21 · Docker Compose |
| **Run it** | `cp .env.example .env && docker compose up --build` → **http://localhost:3000** |
| **Tests** | 220 automated tests across the four services, run in CI on every pull request with a Docker smoke test and an image vulnerability scan |

---

## Contents

| # | Section | What's in it |
|---|---|---|
| 1 | [Quick start](#1-quick-start) | Three commands from a clean machine to a working app |
| 2 | [Getting the code](#2-getting-the-code) | Clone, or `git pull` to update an existing copy |
| 3 | [Prerequisites](#3-prerequisites) | What you need installed, and versions |
| 4 | [Running the app](#4-running-the-app) | Start, check it's healthy, stop, change the port |
| 5 | [Troubleshooting](#5-troubleshooting) | Common startup problems and fixes |
| 6 | [Using the app](#6-using-the-app) | The UI, the API, validation rules |
| 7 | [Architecture](#7-architecture) | Services, request flow, repository layout |
| 8 | [Error handling and resilience](#8-error-handling-and-resilience) | Error codes, retries, timeouts, circuit breaker |
| 9 | [Simulating vendor failures](#9-simulating-vendor-failures) | See retries, outages and auth failures for yourself |
| 10 | [Running the tests](#10-running-the-tests) | Commands, what each suite covers, and the CI pipeline |
| 11 | [Local development without Docker](#11-local-development-without-docker) | Run each service from source |
| 12 | [Configuration](#12-configuration) | Every environment variable in `.env` |
| 13 | [Design decisions and trade-offs](#13-design-decisions-and-trade-offs) | Why it's built this way, and what it costs |
| 14 | [Security notes](#14-security-notes) | Controls in place, and known gaps |
| 15 | [AI usage](#15-ai-usage) | How AI tools were used to build this |
| 16 | [What I would do with more time](#16-what-i-would-do-with-more-time) | Next steps, roughly in priority order |
| 17 | [Further reading](#17-further-reading) | ADRs, assumptions, contract, per-service READMEs |

---

## 1. Quick start

You only need **Git** and **Docker** (with Compose v2).

```bash
git clone https://github.com/pratappadhy2005/commission-quote-app.git
cd commission-quote-app
cp .env.example .env
docker compose up --build
```

Open **http://localhost:3000**, enter a loan amount, a term and a risk band, and select
**Generate Quote**.

The first build takes a few minutes while Gradle and npm download dependencies; later
builds are cached. The app is ready when all four containers report `healthy` (see
[4.2](#42-check-its-running)).

---

## 2. Getting the code

**First time:**

```bash
git clone https://github.com/pratappadhy2005/commission-quote-app.git
cd commission-quote-app
```

**Already cloned? Get the latest:**

```bash
cd commission-quote-app
git checkout main
git pull origin main
docker compose up --build      # rebuild so the containers pick up the new code
```

`.env` is gitignored, so `git pull` never overwrites your local settings. If a new
version adds a variable, compare your `.env` with `.env.example`
(`diff .env .env.example`); without it Compose stops and names the missing variable.

---

## 3. Prerequisites

| To... | You need | Notes |
|---|---|---|
| Run the app | Docker with Compose v2 | Docker Desktop on macOS/Windows, or Docker Engine on Linux. Tested with Docker 29 on Apple Silicon; the base images are multi-arch, so x86 is expected to work too |
| Run the Java tests | Any JDK 17 or newer | The code targets Java 21. The Gradle wrapper (`./gradlew`) downloads Gradle itself, and downloads JDK 21 (Eclipse Temurin, about 200 MB, once) if it isn't installed |
| Run the Node tests / dev servers | Node.js 26 LTS | Node 24.15+ and 22.22+ also work; older versions are refused by `npm ci` with a clear message. Each Node project has an `.nvmrc` |

Nothing else needs installing. No database or cloud account is required.

---

## 4. Running the app

### 4.1 Start

```bash
cp .env.example .env          # once; local development values
docker compose up --build     # foreground, logs in the terminal (Ctrl+C to stop)
# or
docker compose up --build -d  # in the background
```

Startup is ordered by healthchecks: **mock-vendor-api → quote-service → api-gateway →
frontend**. Each one waits until the one it depends on is healthy.

| Service | URL | Reachable from |
|---|---|---|
| frontend (UI + `/api` proxy) | http://localhost:3000 | Your machine only (bound to `127.0.0.1`) |
| api-gateway | `http://api-gateway:8080` | Inside Docker only |
| quote-service | `http://quote-service:8081` | Inside Docker only (internal network) |
| mock-vendor-api | `http://mock-vendor-api:8090` | Inside Docker only (internal network) |

Only the frontend publishes a port. nginx serves the UI and forwards `/api/*` to the
gateway, so the browser talks to a single origin.

### 4.2 Check it's running

```bash
docker compose ps
```

All four services should show `(healthy)`. Then:

```bash
curl -s localhost:3000/healthz                 # → ok (nginx)
curl -s -X POST localhost:3000/api/v1/quotes \
  -H 'Content-Type: application/json' \
  -d '{"loanAmount":250000,"loanTermInMonths":360,"riskBand":"MEDIUM"}'
```

```json
{"quoteId":"8e08dd27-00bc-4cab-a08f-d0c6f1e1caaf","commissionRate":0.0085,"totalCommission":2125.00,
 "loanAmount":250000,"loanTermInMonths":360,"riskBand":"MEDIUM"}
```

### 4.3 Logs, stop, clean up

| Task | Command |
|---|---|
| Follow all logs | `docker compose logs -f` |
| Follow one service | `docker compose logs -f quote-service` |
| Stop (keep containers) | `docker compose stop` |
| Stop and remove containers and networks | `docker compose down` |
| Also remove the built images | `docker compose down --rmi local` |

### 4.4 Use a different port

If port 3000 is taken, set `FRONTEND_PORT` in `.env` (or for one run):

```bash
FRONTEND_PORT=3003 docker compose up --build
```

Then open http://localhost:3003.

---

## 5. Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `required variable VENDOR_ACCEPTED_API_KEYS is missing a value: Set VENDOR_ACCEPTED_API_KEYS in .env (copy .env.example)` | No `.env` file | `cp .env.example .env` |
| `Bind for 0.0.0.0:3000 failed: port is already allocated` | Another app uses port 3000 | Set `FRONTEND_PORT=3003` in `.env` ([4.4](#44-use-a-different-port)) |
| `Cannot connect to the Docker daemon` | Docker isn't running | Start Docker Desktop and retry |
| First build is slow | Dependencies are downloaded once | Wait; later builds use the cache |
| A container is `unhealthy` or restarting | See its logs | `docker compose logs <service>` |
| UI shows "Quote service temporarily unavailable" | quote-service is stopped or restarting | `docker compose ps`, then `docker compose start quote-service` |
| Every quote fails | Chaos settings too aggressive, or mismatched API keys in `.env` | Check `CHAOS_FAILURE_RATE`, and that `VENDOR_API_KEY` is one of `VENDOR_ACCEPTED_API_KEYS` |

---

## 6. Using the app

### 6.1 The UI

1. Enter a **loan amount** (commas are fine: `250,000`), a **loan term** in months and
   a **risk band**.
2. Select **Generate Quote**. The button shows a spinner and is disabled while the
   request is in flight, so it can't be double-submitted.
3. The result shows the **total commission**, the **commission rate** as a percentage,
   the **quote ID**, and the loan details it was calculated for.

Editing the form clears the previous quote, so a quote is never shown next to inputs
it wasn't calculated for. Errors are shown in plain language with a **reference**
(the correlation ID, which matches the backend logs) and a **Try again** button when
retrying could help.

The layout is responsive and accessible: labelled inputs, errors announced to screen
readers, focus moved to the first invalid field, 44 px touch targets.

### 6.2 The API

There is one public endpoint, through the frontend's origin:

`POST /api/v1/quotes`

| Field | Type | Rule |
|---|---|---|
| `loanAmount` | number | Required, 1,000 – 10,000,000, at most 2 decimal places |
| `loanTermInMonths` | integer | Required, 1 – 480 |
| `riskBand` | string | Required, exactly `LOW`, `MEDIUM` or `HIGH` |

Unknown fields are rejected. The response echoes the inputs alongside `quoteId`,
`commissionRate` (a decimal fraction, `0.0085` = 0.85%) and `totalCommission`
(2 decimal places).

Invalid input returns `400` with an error per field:

```json
{"status":400,"title":"Invalid loan details","code":"VALIDATION_FAILED","retryable":false,
 "correlationId":"c65f7214-...","errors":[
   {"field":"loanAmount","message":"Loan amount must be at least 1,000"},
   {"field":"loanTermInMonths","message":"Loan term must be at least 1 month"}]}
```

### 6.3 How the mock calculates commission

The real vendor's formula is unknown, so the mock uses a documented placeholder:

| Risk band | Base rate | Term over 120 months |
|---|---|---|
| LOW | 0.50% | +0.10% |
| MEDIUM | 0.75% | +0.10% |
| HIGH | 1.00% | +0.10% |

`totalCommission = loanAmount × rate`, rounded half-even to 2 decimal places.
Example: $250,000 over 360 months at MEDIUM → 0.85% → **$2,125.00**.

---

## 7. Architecture

```
 Browser
   │  same origin: /  and  /api/*
   ▼
┌──────────────────┐     ┌────────────────┐     ┌──────────────────┐   api-key header   ┌─────────────────────┐
│ frontend         │────▶│ api-gateway    │────▶│ quote-service    │───────────────────▶│ mock-vendor-api     │
│ React + nginx    │     │ Node.js + TS   │     │ Spring Boot      │                    │ Spring Boot         │
│ :3000 (public)   │     │ :8080          │     │ :8081 (internal) │◀───────────────────│ :8090 (internal)    │
└──────────────────┘     └────────────────┘     └──────────────────┘                    └─────────────────────┘
       edge network ─────────────┘└───────────── backend network (internal: no route out) ────────┘
```

| Service | Tech | Responsibility |
|---|---|---|
| `frontend` | React 19, TypeScript, Vite, Tailwind, react-hook-form + zod, TanStack Query; served by nginx | Loan form, client-side validation, loading / result / error states. Only ever calls `/api/*` |
| `api-gateway` | Node.js 26, Express 5, TypeScript | The single backend entry point: route allow-list, CORS, security headers, rate limiting, body size limit, correlation IDs, timeouts. **No business logic** |
| `quote-service` | Spring Boot 4, Java 21, Resilience4j | Business validation. Owns the vendor integration and the vendor API key, retries, circuit breaker, and maps vendor failures to stable error codes |
| `mock-vendor-api` | Spring Boot 4, Java 21 | Stand-in for the external vendor: the agreed contract, `api-key` auth, commission calculation, idempotency, random failures |

### 7.1 What happens on "Generate Quote"

1. The browser validates the form, then sends `POST /api/v1/quotes` to its own origin.
2. **nginx** (frontend container) forwards `/api/` to the gateway.
3. **api-gateway** checks the route is allowed, enforces the 4 KB body limit and the
   rate limit, creates or keeps an `X-Correlation-Id`, and proxies the body
   byte-for-byte to quote-service with a 12 s timeout.
4. **quote-service** validates the business rules, generates one `Idempotency-Key`,
   and calls the vendor with the `api-key` header. Failures that can heal (5xx, 429,
   timeouts, dropped connections) are retried up to 3 attempts with jittered backoff,
   reusing the same idempotency key, behind a circuit breaker.
5. **mock-vendor-api** checks the API key, validates the request, calculates the
   commission (or injects a random failure), and returns `quoteId`, `commissionRate`
   and `totalCommission`.
6. quote-service maps the result, or any failure, to its own response. Vendor errors
   are never passed through as-is.

The vendor client sits behind an interface (`CommissionQuoteClient`), so switching
from the mock to the real vendor is configuration only: `VENDOR_BASE_URL` and
`VENDOR_API_KEY`. Why the system is split this way: [ADR 0001](docs/adr/0001-service-boundaries.md).

### 7.2 Repository layout

```
commission-quote-app/
├── frontend/                 React UI, nginx config, Dockerfile
│   └── src/  api/ · features/quote/ · components/ · lib/
├── api-gateway/              Node.js gateway
│   └── src/  config/ · middleware/ · routes/ · lib/
├── quote-service/            Spring Boot quote API
│   └── src/main/java/.../quote/  api/ · domain/ · vendor/ · observability/
├── mock-vendor-api/          Spring Boot mock vendor
│   └── src/main/java/.../vendor/ api/ · pricing/ · security/ · chaos/ · idempotency/ · observability/
├── contracts/                OpenAPI contract for the vendor API
├── docs/                     ADRs and documented assumptions
├── docker-compose.yml        Whole stack, one command
├── .env.example              Local configuration template (copy to .env)
├── build.gradle.kts, settings.gradle.kts, gradle/   Gradle multi-project build (Kotlin DSL, version catalog)
└── .github/                 CI workflow; Dependabot for base images, Gradle, npm and actions
```

---

## 8. Error handling and resilience

### 8.1 Error responses

Every error, from any service, has the same shape: RFC 9457 Problem Details plus
`code` (stable, for the UI to switch on), `retryable` and `correlationId`.

| Situation | Status | `code` | `retryable` | Answered by |
|---|---|---|---|---|
| Invalid field values | 400 | `VALIDATION_FAILED` (+ `errors[]`) | no | quote-service |
| Malformed JSON, wrong types, unknown fields | 400 | `MALFORMED_REQUEST` | no | quote-service |
| Route not on the allow-list | 404 | `NOT_FOUND` | no | gateway |
| Body over 4 KB | 413 | `PAYLOAD_TOO_LARGE` | no | gateway |
| Over 30 requests/minute per client IP | 429 | `RATE_LIMITED` | yes | gateway |
| Vendor rejected our API key | 502 | `VENDOR_AUTH_FAILED` | no | quote-service |
| Vendor rejected a request we thought valid | 502 | `VENDOR_REJECTED` | no | quote-service |
| Vendor response doesn't match the contract | 502 | `VENDOR_BAD_RESPONSE` | no | quote-service |
| quote-service unreachable | 502 | `UPSTREAM_UNAVAILABLE` | yes | gateway |
| Vendor failing after retries, unreachable, or circuit open | 503 | `VENDOR_UNAVAILABLE` | yes | quote-service |
| Vendor too slow after retries | 504 | `VENDOR_TIMEOUT` | yes | quote-service |
| quote-service slower than 12 s | 504 | `UPSTREAM_TIMEOUT` | yes | gateway |
| Anything unexpected | 500 | `INTERNAL_ERROR` | no | quote-service |

A vendor `401` becomes our `502`, not `401`: the user is fine, it's our credentials
that are wrong. Stack traces and vendor error bodies never reach the client.

### 8.2 Retries, idempotency and the circuit breaker

- **Retry only what can heal:** 5xx, 429, connection failures and timeouts. Never
  other 4xx: a bad request or a bad key won't fix itself.
- **3 attempts**, waiting 200 ms then 400 ms with ±50% jitter, capped at 1 s. A
  vendor `Retry-After` is respected, also capped at 1 s.
- **One `Idempotency-Key` per user request, reused on every retry**, so a retry after a
  lost response returns the original quote instead of creating a duplicate.
- **Circuit breaker** over the last 50 attempts: once at least 20 have been made and
  half failed, it opens for 10 s and requests fail fast with `503 VENDOR_UNAVAILABLE`.
  Only outages count; a `400` or `401` from the vendor is our bug, not vendor health.
- **No retries in the browser.** quote-service already retries; retrying again in the
  browser would multiply the load on a struggling vendor. The user gets **Try again**
  instead, shown only for retryable errors.

### 8.3 Timeout budget

Each inner timeout is shorter than the one around it, so an outer layer never gives up
while an inner one is still working:

| Layer | Timeout |
|---|---|
| quote-service → vendor | connect 1 s, read 2 s |
| quote-service, all retries | ≈ 8 s worst case (3 × 2 s + 2 × 1 s backoff) |
| api-gateway → quote-service | 12 s |
| Browser request | 15 s |
| nginx → api-gateway | 20 s |

---

## 9. Simulating vendor failures

By default the mock vendor fails **20%** of requests (500 or 503 with `Retry-After`) and
makes **5%** deliberately slow (5 s, longer than the client's read timeout). Thanks to
retries, almost every quote still succeeds; watch them happen with
`docker compose logs -f quote-service`.

**Change the failure rate.** Edit `.env`, then `docker compose up -d` (recreates only
what changed):

| Setting in `.env` | What you'll see |
|---|---|
| `CHAOS_FAILURE_RATE=0.8` | Retries in the logs, then often a friendly error with **Try again** |
| `CHAOS_FAILURE_RATE=1.0` | Every quote fails after its retries (`503 VENDOR_UNAVAILABLE`); after about 7 quotes the circuit opens and errors return in milliseconds |
| `CHAOS_FAILURE_RATE=0` and `CHAOS_SLOW_RATE=1.0` | Quotes still succeed, about 2 s slower. The first call times out, but the vendor had already created the quote; the retry, sent with the same `Idempotency-Key`, gets that quote back instead of creating a second one |
| `CHAOS_ENABLED=false` | The vendor never fails |

**Stop a service** to see the other failure paths:

```bash
docker compose stop quote-service   # UI: "Quote service temporarily unavailable" (502)
docker compose start quote-service
```

**Call the vendor directly** (it's only reachable inside Docker, so run curl from the
quote-service container):

```bash
# No api-key header → 401
docker compose exec quote-service curl -s -X POST http://mock-vendor-api:8090/v1/commission-quotes \
  -H 'Content-Type: application/json' \
  -d '{"loanAmount":250000,"loanTermInMonths":360,"riskBand":"LOW"}'

# Valid key, and force an outcome with X-Mock-Scenario: OK | ERROR | UNAVAILABLE | SLOW
docker compose exec quote-service sh -c 'curl -s -i -X POST http://mock-vendor-api:8090/v1/commission-quotes \
  -H "Content-Type: application/json" -H "api-key: $VENDOR_API_KEY" -H "X-Mock-Scenario: UNAVAILABLE" \
  -d "{\"loanAmount\":250000,\"loanTermInMonths\":360,\"riskBand\":\"LOW\"}"'
```

**Trip the rate limit:**

```bash
for i in $(seq 1 35); do
  curl -s -o /dev/null -w '%{http_code} ' -X POST localhost:3000/api/v1/quotes \
    -H 'Content-Type: application/json' -d '{}'
done   # 400 ×30, then 429
```

---

## 10. Running the tests

```bash
./gradlew test                            # mock-vendor-api + quote-service (any JDK 17+; fetches JDK 21 if needed)
(cd api-gateway && npm ci && npm test)    # Node 26 (24.15+ / 22.22+ also work)
(cd frontend    && npm ci && npm test)
```

| Service | Tests | Tools | What's covered |
|---|---|---|---|
| mock-vendor-api | 96 | JUnit 5, Spring MockMvcTester, AssertJ | Pricing and rounding, `api-key` auth (missing, wrong, rotated keys), refusing to start without keys, request validation, failure injection, idempotency (replay, conflicting body) |
| quote-service | 55 | JUnit 5, MockMvcTester, WireMock | Validation and error mapping; against a WireMock vendor: retries, `Retry-After`, timeouts, dropped and malformed responses, idempotency key reuse, circuit breaker; never leaks vendor errors |
| api-gateway | 27 | Vitest, Supertest | Proxying against a stub quote-service, body passed through byte-for-byte, upstream down / slow, rate limiting, CORS, security headers, body limit, config validation, health checks |
| frontend | 42 | Vitest, Testing Library, MSW | Form validation and parsing, API client error handling, loading / result / error states, Try again, server field errors shown on inputs, formatting |
| **Total** | **220** | | |

The frontend tests use MSW with unhandled requests set to fail the test, so nothing
can accidentally hit a real network. Image builds skip tests on purpose; CI runs them.

### 10.1 Continuous integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every pull request and every
push to `main`:

| Job | What it does |
|---|---|
| **Java services** | `./gradlew test` on JDK 21; uploads the test reports if anything fails |
| **api-gateway**, **frontend** | `npm ci` (fails if the lockfile is out of date), type check, tests, production build |
| **Docker smoke test and image scan** | Runs only if the jobs above pass. Starts the stack exactly as the [quick start](#1-quick-start) does, waits for all four containers to be healthy, then through the frontend checks `/healthz`, the CSP header, a real quote (expects $2,125.00) and a validation error (expects `400`). Then scans all four images with Trivy and fails on any **critical** vulnerability that has a fix |

Random vendor failures are turned off for the smoke test (they're covered by unit tests)
so it can't fail by chance. The workflow has read-only permissions, pins third-party
actions to exact commits, and cancels a run when a newer push replaces it.

---

## 11. Local development without Docker

Run each service in its own terminal, in this order. Requires any JDK 17+ (JDK 21 is fetched if
needed) and Node 26.

```bash
# 1. mock vendor on :8090
VENDOR_ACCEPTED_API_KEYS=dev-key ./gradlew :mock-vendor-api:bootRun

# 2. quote-service on :8081
VENDOR_API_KEY=dev-key ./gradlew :quote-service:bootRun

# 3. api-gateway on :8080
cd api-gateway && npm ci && npm run dev

# 4. frontend on :5173 (proxies /api to the gateway)
cd frontend && npm ci && npm run dev
```

Open http://localhost:5173. Each service's README has more detail:
[mock-vendor-api](mock-vendor-api/README.md) · [quote-service](quote-service/README.md) ·
[api-gateway](api-gateway/README.md) · [frontend](frontend/README.md).

---

## 12. Configuration

All settings live in `.env` (copied from [`.env.example`](.env.example)). Compose passes
each one to the service that needs it.

| Variable | Default in `.env.example` | Used by | Purpose |
|---|---|---|---|
| `VENDOR_BASE_URL` | `http://mock-vendor-api:8090` | quote-service | Where the vendor lives. Point at the real vendor here |
| `VENDOR_API_KEY` | `change-me-local-dev-key` | quote-service | Key sent as the `api-key` header. **Required** |
| `VENDOR_ACCEPTED_API_KEYS` | `change-me-local-dev-key` | mock-vendor-api | Comma-separated keys the vendor accepts (allows rotation). **Required** |
| `FRONTEND_PORT` | `3000` | frontend | Host port for the app |
| `CHAOS_ENABLED` | `true` | mock-vendor-api | Turn failure simulation on or off |
| `CHAOS_FAILURE_RATE` | `0.2` | mock-vendor-api | Share of requests that fail (500/503) |
| `CHAOS_SLOW_RATE` | `0.05` | mock-vendor-api | Share of requests that are slow |
| `CHAOS_SLOW_DELAY` | `5s` | mock-vendor-api | How slow "slow" is |
| `CHAOS_SCENARIO_HEADER_ENABLED` | `true` | mock-vendor-api | Allow `X-Mock-Scenario` to force an outcome |
| `QUOTE_SERVICE_URL` | `http://quote-service:8081` | api-gateway | Upstream for `/api/v1/quotes` |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` | api-gateway | Origins allowed to call the API cross-origin |
| `UPSTREAM_TIMEOUT_MS` | `12000` | api-gateway | Timeout for calls to quote-service |
| `RATE_LIMIT_WINDOW_MS` / `RATE_LIMIT_MAX` | `60000` / `30` | api-gateway | Rate limit per client IP |

The services refuse to start if a required key is missing, rather than running
unprotected.

---

## 13. Design decisions and trade-offs

The service split is recorded in [ADR 0001](docs/adr/0001-service-boundaries.md), and
every judgement call the brief left open is in [docs/assumptions.md](docs/assumptions.md).
The main decisions:

| Decision | Why | Trade-off |
|---|---|---|
| **Four services**: UI, gateway, quote-service, mock vendor | Keeps the vendor key in one backend service; edge concerns have one home; the mock is removable | More moving parts than the feature strictly needs. Each service is kept thin, and Compose makes it one command |
| **Node.js gateway, Spring Boot domain service** | The gateway is I/O-bound middleware; Node fits. The vendor integration needs exact money handling and mature resilience tooling; the JVM fits | Two toolchains to maintain. Spring Cloud Gateway would have worked too |
| **Mock vendor as its own deployable**, built from the contract | Behaves like the real external system (auth, failures, latency); swapping to the real vendor is config only | Another service to run locally |
| **Vendor client behind an interface** (anti-corruption layer) | Vendor types and errors stay inside one package; the rest of quote-service never changes when the vendor does | A little more mapping code |
| **`BigDecimal` and half-even rounding** for money | No floating-point errors; banker's rounding avoids a systematic upward bias across many quotes | More verbose than `double` |
| **Gateway forwards the body byte-for-byte** | Parsing and re-serialising JSON would turn `250000.00` into `250000` before it reaches the service handling money | The gateway can't inspect or rewrite bodies (it shouldn't need to) |
| **Retries with one idempotency key, jittered backoff, circuit breaker** | Absorbs the vendor's random failures without duplicate quotes or hammering a vendor that's down | Worst case a user waits about 8 s before a clear error |
| **Nested timeout budget** (2 s → 8 s → 12 s → 15 s → 20 s) | No layer gives up while an inner layer is still working, so errors are always the most specific one | Timeouts must be changed together; they're documented in one table |
| **No browser retries**; Try again only for retryable errors | Avoids multiplying load on a struggling vendor; users aren't offered a retry that can't work | The user clicks once more in the rare case retries are exhausted |
| **One error shape everywhere** (Problem Details + `code`, `retryable`, `correlationId`) | The UI switches on stable codes, not messages; support can trace any error by its reference | Every service has to map its errors to the shared shape |
| **nginx serves the UI and proxies `/api`** | One origin: no CORS in normal use, and a strict CSP of `'self'` | nginx config to maintain |
| **Validation in three layers** (UI, quote-service, vendor) | UI for a fast experience, quote-service as the source of truth, vendor as a real third party would | Rules must be kept in sync (they're tested on both sides) |
| **Text inputs, not `type="number"`** | Number inputs accept `1e5`, change on scroll, and hide unparseable input | Parsing is done in code (with tests) |
| **Gradle Kotlin DSL, version catalog, one multi-project build** | One place for dependency versions; type-checked build scripts | Slightly steeper learning curve than Maven |
| **In-memory idempotency store** in the mock | Good enough for a single-instance mock | A real multi-instance service would need Redis or a database |
| **Tests skipped in image builds** | Fast, cache-friendly images; tests belong in CI | An image is only as trustworthy as the CI run that tested its commit |

---

## 14. Security notes

### 14.1 Controls in place

| Area | Control |
|---|---|
| **Vendor API key** | Lives only in quote-service, read from the environment. Never reaches the browser or the gateway. Masked in logs and `toString()`. `.env` is gitignored; only `.env.example` with placeholder values is committed |
| **Why the gateway doesn't check the `api-key`** | The `api-key` is our credential for the vendor, so only quote-service holds it. The gateway's only caller is the browser, and checking a key there would mean shipping it in the JavaScript bundle, where anyone could read it. User authentication belongs at the gateway, as OIDC, and is listed under [known gaps](#142-known-gaps-out-of-scope-for-this-exercise) |
| **Key verification** (mock vendor) | Keys compared as SHA-256 digests with a constant-time comparison, so response timing doesn't leak how much of a key matched. Several keys can be valid at once, so a key can be rotated without downtime |
| **Fail closed** | Both Spring services refuse to start without their key configuration, rather than running without auth. Compose refuses to start without `.env` |
| **Input validation** | Validated in the UI, in quote-service (source of truth) and again by the vendor. Unknown fields rejected. Bodies capped at 4 KB by the gateway (8 KB at nginx) |
| **Abuse protection** | Rate limit of 30 requests/minute per client IP at the gateway. The gateway trusts exactly one proxy hop (nginx), so it sees the real client IP and can't be fooled by a forged `X-Forwarded-For` |
| **HTTP security headers** | Strict Content Security Policy (`default-src 'self'`, no inline scripts or styles), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `Permissions-Policy`; helmet on the gateway. nginx hides its version |
| **CORS** | Allow-list of origins only. In normal use the UI is same-origin, so CORS isn't needed at all |
| **Errors** | No stack traces, internal details or raw vendor errors in responses. Each error carries a correlation ID instead, to find it in the logs |
| **Logging** | Structured JSON logs. `api-key`, `authorization` and cookie headers are redacted at the gateway, and the vendor key never appears in quote-service logs or error messages (both are tested) |
| **Duplicate protection** | The idempotency key means a retried request can't create two quotes |
| **Network isolation** | Only the frontend publishes a port, bound to `127.0.0.1`. quote-service and the vendor are on an internal Docker network with no route out |
| **Containers** | Non-root users with fixed numeric IDs, read-only file systems, all Linux capabilities dropped, `no-new-privileges`, memory limits |
| **Supply chain** | Base images pinned by version and digest; `npm ci` from lockfiles; actions in CI pinned to exact commits; Dependabot raises weekly updates for all of them. CI scans every image with Trivy and fails on any fixable critical vulnerability. Docker Scout: gateway 0 known vulnerabilities; Java images 1 medium (in the base image); frontend 0 critical, 2 high (busybox and musl, no fix published yet). The npm install scripts of dependencies are allow-listed |

### 14.2 Known gaps (out of scope for this exercise)

| Gap | In production I would... |
|---|---|
| No staff authentication or authorisation | Add OIDC (e.g. the bank's identity provider) at the gateway, and pass user identity downstream |
| Service-to-service traffic is plain HTTP inside Docker | Terminate TLS at the edge, and use mTLS or a service mesh between services |
| Secrets come from a `.env` file | Use a secrets manager (e.g. Vault or AWS Secrets Manager) with rotation |
| No audit trail of quotes | Persist quotes with who requested them and when |
| The mock's `X-Mock-Scenario` header | Test-only; it doesn't exist in a real vendor and can be switched off |

---

## 15. AI usage

The brief asks how AI was used, so here it is plainly.

**Tool:** Claude Code (Anthropic's AI coding assistant), used throughout, in the editor
and terminal.

**What I decided:**

- The overall architecture: four services, with the API key held only by quote-service.
- The stack. I chose Spring Boot for the backend because it's my main stack, a Node.js
  gateway instead of Spring Cloud Gateway to show both, and Gradle instead of Maven.
- Building in phases (scaffolding, mock vendor, quote-service, gateway, frontend,
  Docker, hardening, docs), each on its own branch and pull request, with small commits.
- I reviewed each phase before it was committed, and asked for changes where needed.

**What the AI did:**

- Proposed the detailed plan for each phase, which I adjusted before any code was
  written.
- Wrote most of the code, tests, Dockerfiles and documentation, to that plan.
- Ran the builds, tests and the full Docker stack, and checked the UI in a real browser.

**Problems found by actually running things**, not by reading code, and then fixed:

| Problem | How it was found |
|---|---|
| The mock vendor started with *no* API key protection if the key variable was missing | A startup test; fixed so the app refuses to start |
| The circuit breaker tripped on normal random vendor failures | Running the services together; the window was widened from 20 to 50 calls |
| A slow vendor response could be misreported as a "bad response" instead of a timeout | Testing each commit on a cold JVM |
| The mock vendor crashed in Docker (a Java module missing from the slim runtime image) | The first `docker compose up` |
| 9 critical vulnerabilities in the nginx base image | A Docker Scout scan; fixed by upgrading packages and removing unused ones |

**How I'd use AI on a real team:** the same way: for speed on well-understood work,
with a human owning the design, reviewing every change, and with tests and real runs,
not the AI's say-so, as the evidence that it works. I'm happy to walk through and
change any part of this code in the pairing session.

---

## 16. What I would do with more time

Roughly in priority order:

| # | Item | Why |
|---|---|---|
| 1 | **End-to-end tests** (Playwright) against the Docker stack, in CI | The smoke test covers the API path; this would prove the UI in a real browser, including failure states |
| 2 | **Contract tests** that check quote-service and the mock against `contracts/vendor-commission-api.yaml` | Catches drift from the contract before the real vendor does |
| 3 | **Staff authentication** (OIDC at the gateway) | Required before real staff use it |
| 4 | **Observability**: OpenTelemetry tracing across all services, metrics for retries and circuit breaker state, dashboards and alerts | Correlation IDs already link logs; traces and metrics would show vendor health at a glance |
| 5 | **Persist quotes** (e.g. PostgreSQL) with an audit trail and quote history | Staff will want to find past quotes; compliance will want to know who asked |
| 6 | **Shared idempotency store** (Redis) | Needed once anything runs more than one instance |
| 7 | **Smaller Java images** (distroless or a custom `jlink` runtime) | Roughly halves the ~520 MB images and removes the shell from them |
| 8 | **Secrets manager and Kubernetes manifests / Helm chart** | The path from Compose to a real deployment |
| 9 | **Load testing** (k6) | Tune the rate limit, timeouts and circuit breaker with real numbers instead of estimates |

Small known issue: quote-service error responses show its internal path
(`"instance": "/v1/quotes"`) rather than the public `/api/v1/quotes`.

---

## 17. Further reading

| Document | What it covers |
|---|---|
| [docs/adr/0001-service-boundaries.md](docs/adr/0001-service-boundaries.md) | Why four services, why Node at the edge and Spring Boot for the domain, alternatives considered |
| [docs/assumptions.md](docs/assumptions.md) | Every decision the brief left open: validation rules, money, timeouts, retries, error codes |
| [contracts/vendor-commission-api.yaml](contracts/vendor-commission-api.yaml) | OpenAPI contract for the vendor API |
| [mock-vendor-api/README.md](mock-vendor-api/README.md) | Mock vendor: auth, pricing, failure injection, idempotency |
| [quote-service/README.md](quote-service/README.md) | Quote API, vendor client, resilience settings |
| [api-gateway/README.md](api-gateway/README.md) | Gateway middleware, configuration, errors it answers itself |
| [frontend/README.md](frontend/README.md) | UI structure, behaviour, accessibility |
