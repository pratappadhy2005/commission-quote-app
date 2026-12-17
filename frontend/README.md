# frontend

Staff UI for generating a commission quote. React 19 + TypeScript, built with Vite.
It only talks to the **api-gateway** (`/api/*`, same origin) and never to quote-service
or the vendor.

## Structure

| Path | Responsibility |
|---|---|
| `src/api/` | `requestQuote()`: fetch with 15 s timeout, response validated with zod, every failure turned into one `ApiError` |
| `src/features/quote/` | Form (react-hook-form + zod), result, error panel, `useGenerateQuote` (TanStack Query mutation), error copy per code |
| `src/components/` | Reusable `TextField`, `Button`, `Spinner` |
| `src/lib/format.ts` | AUD currency, rate as %, term in months/years |

## Behaviour worth knowing

- **Validation mirrors quote-service** (1,000–10,000,000, max 2 dp; 1–480 whole months;
  LOW/MEDIUM/HIGH). Field errors returned by the server are shown on the same inputs.
- **Text inputs, not `type="number"`**: number inputs accept `1e5`, change on scroll and
  return `""` for anything they can't parse. Commas and spaces in amounts are accepted.
- **No automatic retries.** quote-service already retries the vendor; retrying in the
  browser as well would multiply load on a struggling vendor. Users get **Try again**,
  but only when the error is `retryable`.
- **Errors show a reference** (the correlation id) that matches the backend logs.
- **Editing the form clears the previous quote**, so a quote is never shown next to
  inputs it wasn't calculated for.
- Accessible: labelled inputs, `aria-invalid` / `aria-describedby`, focus moves to the first
  invalid field, results in a polite live region, errors use `role="alert"`, 44 px touch targets.

## Run

Node 26 LTS (see `.nvmrc`; 24.15+ and 22.22+ also work). The rest of the stack should be running
(gateway on `:8080`).

```bash
cd frontend
npm ci
npm run dev        # http://localhost:5173, proxies /api to the gateway
```

`API_GATEWAY_URL` changes where the dev server proxies `/api` (default `http://localhost:8080`).
`VITE_API_BASE_URL` points the built app at a different origin (default: same origin).

## Test

```bash
npm test           # Vitest + Testing Library + MSW
npm run typecheck
npm run build
```

MSW fakes the backend at the network level, so the real `fetch` code runs in every test,
and any request without a handler fails the test.
