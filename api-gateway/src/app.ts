import express, { type Express } from 'express';
import helmet from 'helmet';
import type { Logger } from 'pino';
import type { Config } from './config/env.js';
import { correlationId } from './middleware/correlation-id.js';
import { corsPolicy } from './middleware/cors.js';
import { errorHandler, notFound } from './middleware/errors.js';
import { apiRateLimit } from './middleware/rate-limit.js';
import { requestLogger } from './middleware/request-logger.js';
import { healthRoutes } from './routes/health.routes.js';
import { quoteRoutes } from './routes/quote.routes.js';

/**
 * Builds the app without starting it, so tests can drive it with Supertest.
 * Middleware order matters and reads top to bottom.
 */
export function createApp(config: Config, logger: Logger): Express {
  const app = express();
  app.set('trust proxy', config.trustProxyHops);

  app.use(correlationId); // first, so every log line and error carries it
  app.use(requestLogger(logger));
  app.use(helmet()); // security headers; also removes X-Powered-By

  app.use(healthRoutes(config.quoteServiceUrl)); // not rate limited: probes call it often

  app.use('/api', corsPolicy(config.corsAllowedOrigins));
  app.use('/api', apiRateLimit(config.rateLimitWindowMs, config.rateLimitMax));
  app.use('/api', quoteRoutes({
    target: config.quoteServiceUrl,
    timeoutMs: config.upstreamTimeoutMs,
    bodyLimit: config.bodyLimit,
    logger,
  }));

  app.use(notFound);
  app.use(errorHandler(logger));
  return app;
}
