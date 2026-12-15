import express, { type Router } from 'express';

/**
 * /health - liveness: the process is up. Never depends on anything else, so an outage
 *           elsewhere doesn't get the gateway restarted for no reason.
 * /ready  - readiness: quote-service is reachable, so it's worth sending traffic here.
 */
export function healthRoutes(quoteServiceUrl: string, checkTimeoutMs = 2_000): Router {
  const router = express.Router();

  router.get('/health', (_req, res) => {
    res.json({ status: 'UP' });
  });

  router.get('/ready', async (_req, res) => {
    try {
      const upstream = await fetch(`${quoteServiceUrl}/actuator/health/readiness`, {
        signal: AbortSignal.timeout(checkTimeoutMs),
      });
      const ready = upstream.ok;
      res.status(ready ? 200 : 503).json({ status: ready ? 'UP' : 'DOWN', quoteService: ready ? 'UP' : 'DOWN' });
    } catch {
      res.status(503).json({ status: 'DOWN', quoteService: 'DOWN' });
    }
  });

  return router;
}
