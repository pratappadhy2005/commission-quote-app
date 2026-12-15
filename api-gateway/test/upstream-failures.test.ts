import request from 'supertest';
import { afterEach, describe, expect, it } from 'vitest';
import { createApp } from '../src/app.js';
import { json, silentLogger, startUpstream, testConfig, unreachableUrl, type StubUpstream } from './helpers.js';

const BODY = '{"loanAmount": 5000, "loanTermInMonths": 12, "riskBand": "LOW"}';

describe('when quote-service fails', () => {
  let upstream: StubUpstream | undefined;
  afterEach(async () => {
    await upstream?.close();
    upstream = undefined;
  });

  it('returns 502 UPSTREAM_UNAVAILABLE when quote-service is down', async () => {
    const app = createApp(testConfig({ quoteServiceUrl: await unreachableUrl() }), silentLogger);

    const res = await request(app).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect(res.status).toBe(502);
    expect(res.headers['content-type']).toContain('application/problem+json');
    expect(res.body).toMatchObject({ code: 'UPSTREAM_UNAVAILABLE', retryable: true, status: 502 });
    expect(res.body.correlationId).toBe(res.headers['x-correlation-id']);
  });

  it('returns 504 UPSTREAM_TIMEOUT when quote-service is too slow', async () => {
    upstream = await startUpstream((req, res) => {
      setTimeout(() => json(res, 200, {}), 1_000);
    });
    const app = createApp(testConfig({ quoteServiceUrl: upstream.url, upstreamTimeoutMs: 200 }), silentLogger);

    const res = await request(app).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect(res.status).toBe(504);
    expect(res.body).toMatchObject({ code: 'UPSTREAM_TIMEOUT', retryable: true });
  });

  it('returns 502 when quote-service drops the connection mid-request', async () => {
    upstream = await startUpstream((req, res) => res.socket?.destroy());
    const app = createApp(testConfig({ quoteServiceUrl: upstream.url }), silentLogger);

    const res = await request(app).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect(res.status).toBe(502);
    expect(res.body.code).toBe('UPSTREAM_UNAVAILABLE');
  });
});
