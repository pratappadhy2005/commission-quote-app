import request from 'supertest';
import { describe, expect, it } from 'vitest';
import { createApp } from '../src/app.js';
import { json, silentLogger, startUpstream, testConfig, unreachableUrl } from './helpers.js';

describe('health', () => {
  it('reports liveness without depending on quote-service', async () => {
    const app = createApp(testConfig({ quoteServiceUrl: await unreachableUrl() }), silentLogger);

    const res = await request(app).get('/health');

    expect(res.status).toBe(200);
    expect(res.body).toEqual({ status: 'UP' });
  });

  it('is ready when quote-service is ready', async () => {
    const upstream = await startUpstream((req, res) =>
      req.url === '/actuator/health/readiness' ? json(res, 200, { status: 'UP' }) : json(res, 404, {}));
    try {
      const app = createApp(testConfig({ quoteServiceUrl: upstream.url }), silentLogger);

      const res = await request(app).get('/ready');

      expect(res.status).toBe(200);
      expect(res.body).toEqual({ status: 'UP', quoteService: 'UP' });
    } finally {
      await upstream.close();
    }
  });

  it('is not ready when quote-service is down', async () => {
    const app = createApp(testConfig({ quoteServiceUrl: await unreachableUrl() }), silentLogger);

    const res = await request(app).get('/ready');

    expect(res.status).toBe(503);
    expect(res.body).toEqual({ status: 'DOWN', quoteService: 'DOWN' });
  });
});
