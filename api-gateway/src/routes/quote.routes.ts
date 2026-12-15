import type { ClientRequest, IncomingMessage, ServerResponse } from 'node:http';
import type { Socket } from 'node:net';
import express, { type Request, type Response, type Router } from 'express';
import { createProxyMiddleware } from 'http-proxy-middleware';
import type { Logger } from 'pino';
import { sendProblem } from '../lib/problem.js';

export interface QuoteProxyOptions {
  target: string;
  timeoutMs: number;
  bodyLimit: string;
  logger: Logger;
}

/** Explicit allow-list: the gateway only exposes what the frontend needs. */
const ALLOWED_ROUTES = new Set(['POST /v1/quotes']);

/**
 * Proxies POST /api/v1/quotes to quote-service's POST /v1/quotes.
 *
 * <ul>
 *   <li>The body is read raw, up to the size limit, and the exact bytes are forwarded.
 *       It is never parsed and re-serialised (that would turn 250000.00 into 250000).</li>
 *   <li>quote-service's own responses, including its Problem Details errors, pass through
 *       unchanged. The gateway only answers itself when quote-service can't.</li>
 * </ul>
 */
export function quoteRoutes(options: QuoteProxyOptions): Router {
  // The proxy's timeout and a crashed upstream raise the same "socket hang up" error, so
  // requests whose upstream call timed out are remembered to tell the two apart.
  const timedOut = new WeakSet<IncomingMessage>();

  const proxy = createProxyMiddleware<Request, Response>({
    target: options.target,
    changeOrigin: true,
    xfwd: true,
    proxyTimeout: options.timeoutMs,
    pathFilter: (path, req) => ALLOWED_ROUTES.has(`${req.method} ${path}`),
    on: {
      proxyReq: (proxyReq: ClientRequest, req: Request) => {
        proxyReq.on('timeout', () => timedOut.add(req));
        // Nothing downstream needs browser cookies.
        proxyReq.removeHeader('cookie');
        forwardRawBody(proxyReq, req);
      },
      error: (err: Error, req: Request, res: Response | Socket) => {
        if (!isHttpResponse(res)) return;
        const upstreamTimedOut = timedOut.has(req);
        options.logger.warn(
          { correlationId: res.locals.correlationId, error: err.message, upstreamTimedOut },
          'quote-service call failed',
        );
        sendProblem(res, upstreamTimedOut
          ? {
              status: 504,
              code: 'UPSTREAM_TIMEOUT',
              title: 'Quote request timed out',
              detail: 'The quote service took too long to respond. Please try again.',
              retryable: true,
            }
          : {
              status: 502,
              code: 'UPSTREAM_UNAVAILABLE',
              title: 'Quote service unavailable',
              detail: 'The quote service could not be reached. Please try again shortly.',
              retryable: true,
            });
      },
    },
  });

  const router = express.Router();
  router.use(express.raw({ type: () => true, limit: options.bodyLimit }));
  router.use(proxy);
  return router;
}

/** Re-sends the body the raw parser already read from the client, byte for byte. */
function forwardRawBody(proxyReq: ClientRequest, req: Request): void {
  const body: unknown = req.body;
  if (!req.readableEnded || !Buffer.isBuffer(body) || body.length === 0) {
    return;
  }
  proxyReq.setHeader('Content-Length', body.length);
  proxyReq.write(body);
}

function isHttpResponse(res: Response | Socket): res is Response {
  return (res as ServerResponse).setHeader !== undefined;
}
