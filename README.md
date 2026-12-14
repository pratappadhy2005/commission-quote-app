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

- Docker + Docker Compose
- For local development without Docker: JDK 21 and Node.js 22

## Quick start

_TODO: filled in when docker compose is added._

## Running the tests

_TODO_

## Simulating vendor failures

_TODO_

## Design decisions & trade-offs

_TODO: see `docs/adr/` in the meantime._

## Security notes

_TODO_

## AI usage

_TODO: kept up to date as the project is built._

## What I would do with more time

_TODO_
