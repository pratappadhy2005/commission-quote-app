# Commission Quote App

Staff enter loan details and get a commission quote from a third-party vendor
API. The vendor API isn't available yet, so this repo also contains a mock
of it, built against the agreed contract.

> **Status:** work in progress. Sections marked _TODO_ are filled in as each
> part is built.

## Architecture

```
 Browser
   │  /api/*
   ▼
┌──────────────┐     ┌────────────────┐     ┌──────────────────┐   api-key header   ┌─────────────────────┐
│ frontend     │────▶│ api-gateway    │────▶│ quote-service    │───────────────────▶│ mock-vendor-api     │
│ React + Vite │     │ Node.js + TS   │     │ Spring Boot      │                    │ Spring Boot         │
│ :3000        │     │ :8080          │     │ :8081 (internal) │◀───────────────────│ :8090 (internal)    │
└──────────────┘     └────────────────┘     └──────────────────┘                    └─────────────────────┘
```

| Service | Responsibility |
|---|---|
| `frontend` | Loan form, client-side validation, loading / result / error states |
| `api-gateway` | Single entry point: routing, CORS, rate limiting, correlation IDs, timeouts |
| `quote-service` | Business validation; owns the vendor integration, the vendor API key, retries and error mapping |
| `mock-vendor-api` | Stand-in for the external vendor: contract, `api-key` auth, commission calculation, random failures |

Why it is split this way: [ADR 0001](docs/adr/0001-service-boundaries.md).
Vendor contract: [contracts/vendor-commission-api.yaml](contracts/vendor-commission-api.yaml).
Assumptions: [docs/assumptions.md](docs/assumptions.md).

## Prerequisites

- Docker with Compose v2
- For local development without Docker: JDK 21 and Node.js 26 LTS (22.12+ works)

## Quick start

Requires Docker with Compose v2.

```bash
cp .env.example .env        # local dev values; .env is gitignored
docker compose up --build
```

Open **http://localhost:3000**. The first build takes a few minutes (Gradle and npm
downloads); later builds are cached.

- Only the frontend publishes a port (`127.0.0.1:3000`). nginx serves the app and forwards
  `/api` to the gateway, so the browser talks to a single origin.
- The gateway, quote-service and mock vendor are only reachable inside Docker. quote-service
  and the vendor are on an `internal` network with no route out.
- Startup is ordered by healthchecks: vendor → quote-service → gateway → frontend.
- `docker compose down` stops everything.
- Port 3000 already taken? Set `FRONTEND_PORT=3003` in `.env` (or prefix the command with it)
  and open that port instead.

Without a `.env` file, Compose refuses to start and names the missing variable.

The API works through the same port:

```bash
curl -s -X POST localhost:3000/api/v1/quotes \
  -H 'Content-Type: application/json' \
  -d '{"loanAmount":250000,"loanTermInMonths":360,"riskBand":"MEDIUM"}'
```

To run services outside Docker (for development), see each service's README:
[mock-vendor-api](mock-vendor-api/README.md), [quote-service](quote-service/README.md),
[api-gateway](api-gateway/README.md), [frontend](frontend/README.md).

## Running the tests

```bash
./gradlew test                         # mock-vendor-api + quote-service (JDK 21)
(cd api-gateway && npm ci && npm test) # Node 22.12+ / 24 / 26
(cd frontend && npm ci && npm test)
```

Image builds skip tests on purpose; they run here and would run in CI.

## Simulating vendor failures

The mock vendor fails at random by default (20% errors, 5% slow responses). quote-service
retries, so most requests still succeed. To see the failure handling, change `.env` and
restart:

```bash
# Vendor fails most of the time: watch retries, then a friendly error with "Try again"
CHAOS_FAILURE_RATE=0.8
# Vendor never fails
CHAOS_ENABLED=false
```

```bash
docker compose up -d            # recreates only what changed
docker compose logs -f quote-service
```

Stopping a service shows the other failure paths:

```bash
docker compose stop quote-service   # UI: "Quote service temporarily unavailable" (502)
docker compose start quote-service
```

## Design decisions & trade-offs

_TODO: see `docs/adr/` in the meantime._

## Security notes

_TODO_

## AI usage

_TODO: kept up to date as the project is built._

## What I would do with more time

_TODO_
