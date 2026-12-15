import request from 'supertest';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { createApp } from '../src/app.js';
import { json, silentLogger, startUpstream, testConfig, type StubUpstream } from './helpers.js';

const BODY = '{"loanAmount": 5000, "loanTermInMonths": 12, "riskBand": "LOW"}';
const FRONTEND = 'http://localhost:3000';

describe('security', () => {
  let upstream: StubUpstream;
  beforeEach(async () => {
    upstream = await startUpstream((req, res) => json(res, 200, { ok: true }));
  });
  afterEach(() => upstream.close());

  const app = (overrides = {}) =>
    createApp(testConfig({ quoteServiceUrl: upstream.url, ...overrides }), silentLogger);

  it('sets security headers and hides the framework', async () => {
    const res = await request(app()).get('/health');

    expect(res.headers['x-content-type-options']).toBe('nosniff');
    expect(res.headers['x-frame-options']).toBeDefined();
    expect(res.headers['x-powered-by']).toBeUndefined();
  });

  describe('CORS', () => {
    it('allows the frontend origin and exposes the correlation id', async () => {
      const res = await request(app()).post('/api/v1/quotes')
        .set('Origin', FRONTEND).set('Content-Type', 'application/json').send(BODY);

      expect(res.headers['access-control-allow-origin']).toBe(FRONTEND);
      expect(res.headers['access-control-expose-headers']).toContain('X-Correlation-Id');
    });

    it('gives other origins no CORS headers, so browsers block them', async () => {
      const res = await request(app()).post('/api/v1/quotes')
        .set('Origin', 'https://evil.example').set('Content-Type', 'application/json').send(BODY);

      expect(res.headers['access-control-allow-origin']).toBeUndefined();
    });

    it('answers preflight requests from the frontend', async () => {
      const res = await request(app()).options('/api/v1/quotes')
        .set('Origin', FRONTEND)
        .set('Access-Control-Request-Method', 'POST')
        .set('Access-Control-Request-Headers', 'Content-Type');

      expect(res.status).toBe(204);
      expect(res.headers['access-control-allow-methods']).toContain('POST');
      expect(upstream.requests).toHaveLength(0);
    });
  });

  it('rejects bodies over the limit without calling quote-service', async () => {
    const huge = JSON.stringify({ loanAmount: 5000, padding: 'x'.repeat(5_000) });

    const res = await request(app()).post('/api/v1/quotes').set('Content-Type', 'application/json').send(huge);

    expect(res.status).toBe(413);
    expect(res.body).toMatchObject({ code: 'PAYLOAD_TOO_LARGE', retryable: false });
    expect(upstream.requests).toHaveLength(0);
  });

  it('rate limits per client and says when to retry', async () => {
    const limited = app({ rateLimitMax: 2 });
    const send = () => request(limited).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect((await send()).status).toBe(200);
    expect((await send()).status).toBe(200);
    const res = await send();

    expect(res.status).toBe(429);
    expect(res.body).toMatchObject({ code: 'RATE_LIMITED', retryable: true });
    expect(res.headers['retry-after']).toBeDefined();
    expect(upstream.requests).toHaveLength(2);
  });

  it('does not rate limit health checks', async () => {
    const limited = app({ rateLimitMax: 1 });

    for (let i = 0; i < 3; i++) {
      expect((await request(limited).get('/health')).status).toBe(200);
    }
  });
});
