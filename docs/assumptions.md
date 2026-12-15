# Assumptions

The brief leaves these points open. I made a call on each and wrote it down
here so it's easy to challenge or change later.

## Input validation

| Field | Rule | Reasoning |
|---|---|---|
| `loanAmount` | Required, 1,000 – 10,000,000, at most 2 decimal places | Rules out zero, negative and absurd values; currency has cents, not fractions of a cent |
| `loanTermInMonths` | Required, whole number, 1 – 480 | 480 months = 40 years, a generous upper bound for home loans |
| `riskBand` | Required, exactly `LOW`, `MEDIUM` or `HIGH` | The contract is strict, so lowercase values are rejected rather than silently fixed |

- **Defence in depth:** the frontend validates for a good user experience;
  quote-service is the source of truth; the vendor validates again, as a real
  third party would.
- Unknown JSON fields are rejected. A field the client thinks it sent but we
  ignore would hide bugs.
- Request bodies are capped at 4 KB.

## Money and rates

- Money is handled as `BigDecimal` on the backend, never as `double`.
- `commissionRate` is a **decimal fraction** (`0.0075`). The UI shows it as a
  percentage (`0.75%`).
- `totalCommission` is rounded to 2 decimal places with **HALF_EVEN**
  (banker's rounding), which avoids systematic upward bias across many quotes.
- Currency is AUD and is not part of the contract.

## Mock commission formula

The real vendor's formula is unknown, so the mock uses a simple, documented
placeholder:

| Risk band | Base rate |
|---|---|
| LOW | 0.50% |
| MEDIUM | 0.75% |
| HIGH | 1.00% |

- Add **0.10%** when the term is longer than 120 months.
- `totalCommission = loanAmount × rate`, rounded HALF_EVEN to 2 dp.

## Failure simulation (mock vendor)

Configurable through environment variables. The defaults are:

- 20% of requests fail at random with `500` or `503`. Every `503` includes
  `Retry-After: 1`.
- 5% of requests are deliberately slow (5 s, longer than the client's read
  timeout). The quote is created *before* the delay, which models "the vendor
  did the work but the response was lost". A retry with the same
  `Idempotency-Key` gets the original quote back.
- Normal requests get 100–600 ms of random latency.
- An `X-Mock-Scenario: OK | ERROR | UNAVAILABLE | SLOW` header forces a
  specific outcome for demos and tests. It can be switched off with
  `CHAOS_SCENARIO_HEADER_ENABLED=false` and would not exist in a real vendor.
- A replayed idempotent request returns the stored quote without a new failure
  roll.

## Idempotency (mock vendor)

- Keys are 1–64 characters: letters, digits, `-` or `_`. Anything else → `400`.
- Reusing a key with a different request body → `422`.
- `1000` and `1000.00` count as the same amount.
- Keys are kept in memory for 10 minutes. That's fine for a single-instance
  mock; a real service would use a shared store (Redis or a database).

## Timeout budget

Each inner timeout is shorter than the one wrapping it, so the outer layer
never gives up while the inner one is still working:

| Layer | Timeout |
|---|---|
| quote-service → vendor | connect 1 s, read 2 s (normal vendor latency is at most 600 ms; a "slow" vendor response takes 5 s) |
| quote-service retries | 3 attempts in total. Waits: 200 ms, then 400 ms, each ±50% jitter, capped at 1 s. A vendor `Retry-After` is respected but also capped at 1 s |
| quote-service worst case | 3 × 2 s + 2 × 1 s ≈ **8 s** |
| api-gateway → quote-service | 12 s |
| Browser request | 15 s |

## Retries, idempotency and circuit breaker

- Retry only on `5xx`, `429`, connection errors and timeouts. Never on other
  `4xx`: a bad request or a bad key won't fix itself.
- quote-service sends one `Idempotency-Key` per user request and reuses it on
  every retry, so a retry after a lost response can't create a duplicate quote.
- The circuit breaker counts every attempt (retries included) over the last 50
  attempts. Once at least 20 have been made and 50% or more failed, it opens for
  10 s and calls fail immediately with `503 VENDOR_UNAVAILABLE`.
  - The window was first 20 attempts with a minimum of 10. Running the services
    together showed that was too small: normal random vendor failures tripped it
    by chance.
- Only outages count against the breaker. A `401` or `400` from the vendor is
  our problem, so it doesn't open the circuit.

## Error responses (quote-service)

Every error is RFC 9457 Problem Details plus `code`, `retryable` and
`correlationId`. Vendor errors are never passed through as-is:

| Situation | Status | `code` | `retryable` |
|---|---|---|---|
| Invalid field values | 400 | `VALIDATION_FAILED` (+ `errors[]`) | no |
| Malformed JSON, wrong types, unknown fields | 400 | `MALFORMED_REQUEST` | no |
| Vendor 5xx/429 after retries, unreachable, or circuit open | 503 | `VENDOR_UNAVAILABLE` | yes |
| Vendor too slow after retries | 504 | `VENDOR_TIMEOUT` | yes |
| Vendor rejected our API key (401/403) | 502 | `VENDOR_AUTH_FAILED` | no |
| Vendor rejected a request we thought was valid | 502 | `VENDOR_REJECTED` | no |
| Vendor response doesn't match the contract | 502 | `VENDOR_BAD_RESPONSE` | no |
| Anything unexpected | 500 | `INTERNAL_ERROR` | no |

A vendor `401` becomes `502`, not `401`: the user is authenticated fine; it's
our credentials that are wrong.

## Error responses (api-gateway)

The gateway passes quote-service's responses through unchanged and only answers
itself when quote-service can't. Same Problem Details shape:

| Situation | Status | `code` | `retryable` |
|---|---|---|---|
| Route not on the allow-list | 404 | `NOT_FOUND` | no |
| Body over 4 KB | 413 | `PAYLOAD_TOO_LARGE` | no |
| Over the rate limit (30/min per IP) | 429 | `RATE_LIMITED` | yes |
| quote-service unreachable | 502 | `UPSTREAM_UNAVAILABLE` | yes |
| quote-service slower than 12 s | 504 | `UPSTREAM_TIMEOUT` | yes |

## Out of scope for now

- Staff authentication and authorisation (the gateway is where it would go)
- Persisting quotes and quote history
- Multiple currencies
