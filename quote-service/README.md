# quote-service

Owns the "generate a commission quote" use case and is the **only** service that
talks to the third-party vendor. It holds the vendor API key; nothing else does.

## Layout

| Package | Responsibility |
|---|---|
| `api` | `POST /v1/quotes`, request validation, failure → Problem Details with stable `code` |
| `domain` | `QuoteService` use case and the `CommissionQuoteClient` port. No HTTP or vendor types |
| `vendor` | Anti-corruption layer: HTTP client, vendor DTOs, retry + circuit breaker, typed `VendorException`s |
| `observability` | `X-Correlation-Id` in logs, responses and outgoing vendor calls |

Switching to the real vendor is configuration only: `VENDOR_BASE_URL` and `VENDOR_API_KEY`.

## Resilience

- Timeouts: connect 1 s, read 2 s.
- Retry: 3 attempts on 5xx/429/timeouts/connection errors only, exponential backoff with
  jitter, `Retry-After` respected (capped). The same `Idempotency-Key` is sent on every attempt.
- Circuit breaker: opens when ≥50% of the last 50 attempts failed (min 20), fails fast for 10 s.

The full timeout budget and error-code table are in [docs/assumptions.md](../docs/assumptions.md).

## Run locally

Start the mock vendor first (see [mock-vendor-api](../mock-vendor-api/README.md)), then, from the repo root:

```bash
VENDOR_API_KEY=dev-key ./gradlew :quote-service:bootRun
```

The service **refuses to start** without `VENDOR_API_KEY`.

```bash
curl -i -X POST localhost:8081/v1/quotes \
  -H 'Content-Type: application/json' \
  -d '{"loanAmount":250000.00,"loanTermInMonths":360,"riskBand":"MEDIUM"}'
```

## Test

```bash
./gradlew :quote-service:test
```

- `vendor/HttpCommissionQuoteClientTest`: the client against WireMock (retries,
  idempotency key reuse, timeouts, 401/400 not retried, bad bodies, circuit breaker).
- `vendor/VendorResilienceTest`: backoff maths and Retry-After capping.
- `api/QuoteControllerTest`: validation and every failure → status/code/retryable.
- `QuoteFlowIntegrationTest`: the whole service wired by Spring against WireMock.
