import request from 'supertest';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { createApp } from '../src/app.js';
import { json, silentLogger, startUpstream, testConfig, type StubUpstream } from './helpers.js';

const BODY = '{"loanAmount": 250000.00, "loanTermInMonths": 360, "riskBand": "MEDIUM"}';

describe('quote proxy', () => {
  let upstream: StubUpstream;

  beforeEach(async () => {
    upstream = await startUpstream((req, res) =>
      json(res, 200, { quoteId: 'q-1', commissionRate: 0.0085, totalCommission: 2125.0 }));
  });
  afterEach(() => upstream.close());

  const app = () => createApp(testConfig({ quoteServiceUrl: upstream.url }), silentLogger);

  it('forwards POST /api/v1/quotes to /v1/quotes on quote-service', async () => {
    const res = await request(app()).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect(res.status).toBe(200);
    expect(res.body).toEqual({ quoteId: 'q-1', commissionRate: 0.0085, totalCommission: 2125 });
    expect(upstream.requests).toHaveLength(1);
    expect(upstream.requests[0]?.method).toBe('POST');
    expect(upstream.requests[0]?.url).toBe('/v1/quotes');
  });

  it('forwards the body byte for byte (250000.00 stays 250000.00)', async () => {
    await request(app()).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect(upstream.requests[0]?.body).toBe(BODY);
    expect(upstream.requests[0]?.headers['content-type']).toBe('application/json');
  });

  it('passes quote-service errors through unchanged', async () => {
    await upstream.close();
    const problem = { status: 503, code: 'VENDOR_UNAVAILABLE', retryable: true };
    upstream = await startUpstream((req, res) => json(res, 503, problem, 'application/problem+json'));

    const res = await request(app()).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    expect(res.status).toBe(503);
    expect(res.headers['content-type']).toContain('application/problem+json');
    expect(res.body).toEqual(problem);
  });

  it('creates a correlation id, forwards it and echoes it back', async () => {
    const res = await request(app()).post('/api/v1/quotes').set('Content-Type', 'application/json').send(BODY);

    const id = res.headers['x-correlation-id'];
    expect(id).toMatch(/^[0-9a-f-]{36}$/);
    expect(upstream.requests[0]?.headers['x-correlation-id']).toBe(id);
  });

  it('keeps a well-formed incoming correlation id', async () => {
    const res = await request(app()).post('/api/v1/quotes')
      .set('Content-Type', 'application/json').set('X-Correlation-Id', 'trace-123').send(BODY);

    expect(res.headers['x-correlation-id']).toBe('trace-123');
    expect(upstream.requests[0]?.headers['x-correlation-id']).toBe('trace-123');
  });

  it('replaces an unsafe correlation id', async () => {
    const res = await request(app()).post('/api/v1/quotes')
      .set('Content-Type', 'application/json').set('X-Correlation-Id', 'bad id\tinjected').send(BODY);

    expect(res.headers['x-correlation-id']).toMatch(/^[0-9a-f-]{36}$/);
  });

  it('does not forward browser cookies', async () => {
    await request(app()).post('/api/v1/quotes')
      .set('Content-Type', 'application/json').set('Cookie', 'session=secret').send(BODY);

    expect(upstream.requests[0]?.headers.cookie).toBeUndefined();
  });

  it.each([
    ['GET', '/api/v1/quotes'],
    ['POST', '/api/v1/other'],
    ['POST', '/api/actuator/health'],
    ['POST', '/v1/quotes'],
  ])('does not proxy %s %s (not on the allow-list)', async (method, path) => {
    const res = await request(app())[method === 'GET' ? 'get' : 'post'](path);

    expect(res.status).toBe(404);
    expect(res.body.code).toBe('NOT_FOUND');
    expect(upstream.requests).toHaveLength(0);
  });
});
