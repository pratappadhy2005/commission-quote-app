# ADR 0001: Service boundaries

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

Staff need to request commission quotes from an external vendor API. That API
isn't available yet, but its contract and its authentication (an `api-key`
header) are agreed. We have to build against a mock now and switch to the real
vendor later without rewriting the app.

Constraints:

- The vendor API key is a secret. It must never reach the browser.
- The vendor is unreliable (it fails at random), so the integration needs
  timeouts, retries and clear error handling.
- This is the foundation of a real app. Staff authentication, quote history
  and more vendors are likely to come next.

## Decision

Four deployables:

1. **frontend** (React + TypeScript): presentation and input validation only.
   It only calls `/api/*`.
2. **api-gateway** (Node.js + TypeScript): the only public backend entry point.
   It handles cross-cutting concerns: routing, CORS, security headers, rate
   limiting, request size limits, correlation IDs and timeouts. **No business
   logic.** Staff authentication (OIDC/JWT) would go here later.
3. **quote-service** (Spring Boot): owns the quote use case and the **only**
   integration with the vendor. It holds the vendor API key, validates the
   business rules, and applies the resilience policy (timeouts, retries,
   circuit breaker). It maps vendor failures to stable error codes of our own.
   The vendor client sits behind an interface (an anti-corruption layer), so
   the rest of the service never sees vendor types.
4. **mock-vendor-api** (Spring Boot): implements the agreed contract and its
   security. It simulates real-world failures. It's a separate deployable
   because it stands in for an external system and gets removed when the real
   vendor goes live. Switching is a config change (`VENDOR_BASE_URL`,
   `VENDOR_API_KEY`).

Only `frontend` and `api-gateway` publish ports. `quote-service` and
`mock-vendor-api` sit on an internal network.

### Why Node.js at the edge and Spring Boot for the domain

- The gateway is I/O-bound proxying plus middleware, and holds no domain
  logic. Node's event loop and the Express middleware model fit that well.
- The vendor integration needs exact money handling (`BigDecimal`), a strongly
  typed contract and mature resilience tooling (Resilience4j). The JVM and
  Spring are strongest there.

## Consequences

- **+** The secret stays in one backend service. The browser and the gateway
  never see it.
- **+** Replacing the mock with the real vendor touches config, and at most
  quote-service's `vendor` package.
- **+** Cross-cutting concerns live in one place. quote-service can stay
  focused on the quote use case.
- **−** Four services is more than the feature strictly needs: more Dockerfiles,
  more hops and more local setup. I accept that because the brief asks for a
  foundation to build on, and each service stays deliberately thin.
- **−** Two backend stacks (Node and JVM) mean two toolchains. Docker Compose
  gives a single command to run everything.

## Alternatives considered

- **Frontend calls the vendor directly.** Rejected: it would expose the API key
  to every browser.
- **A single Spring Boot app (UI + API + mock).** The simplest option and a
  reasonable choice for a prototype. Rejected because the mock would be mixed
  in with production code, and edge concerns would have no clear home as the
  app grows.
- **Spring Cloud Gateway instead of Node.js.** A good option too. I chose Node
  to keep the gateway lightweight and because I'm comfortable maintaining it.
  Either would meet the requirements.
