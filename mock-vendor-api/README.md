# mock-vendor-api

Stand-in for the third-party Commission Quote API, built to the agreed contract in
[`contracts/vendor-commission-api.yaml`](../contracts/vendor-commission-api.yaml).
It's removed when the real vendor goes live.

## What it does

| Concern | Where |
|---|---|
| `POST /v1/commission-quotes` | `api/CommissionQuoteController` → `quote/CommissionQuoteService` |
| Commission formula (BigDecimal, HALF_EVEN) | `pricing/CommissionCalculator` |
| `api-key` header, constant-time check, multiple keys for rotation | `security/` |
| Random 500/503, slow responses, latency | `chaos/FailureInjector` |
| `Idempotency-Key` replay | `idempotency/IdempotencyStore` |
| `X-Correlation-Id` in logs and responses | `observability/CorrelationIdFilter` |
| All errors as RFC 9457 Problem Details | `api/ApiExceptionHandler`, `security/ProblemDetailAuthenticationEntryPoint` |

## Run locally

From the repo root (any JDK 17+; Gradle fetches JDK 21 if it isn't installed):

```bash
VENDOR_ACCEPTED_API_KEYS=dev-key ./gradlew :mock-vendor-api:bootRun
```

The app **refuses to start** without `VENDOR_ACCEPTED_API_KEYS`.

```bash
# 401 - no key
curl -i -X POST localhost:8090/v1/commission-quotes \
  -H 'Content-Type: application/json' \
  -d '{"loanAmount":250000.00,"loanTermInMonths":360,"riskBand":"MEDIUM"}'

# 200 - forced success (random failures are on by default)
curl -i -X POST localhost:8090/v1/commission-quotes \
  -H 'api-key: dev-key' -H 'X-Mock-Scenario: OK' \
  -H 'Content-Type: application/json' \
  -d '{"loanAmount":250000.00,"loanTermInMonths":360,"riskBand":"MEDIUM"}'
```

Configuration (environment variables): see [`.env.example`](../.env.example).

## Test

```bash
./gradlew :mock-vendor-api:test
```
