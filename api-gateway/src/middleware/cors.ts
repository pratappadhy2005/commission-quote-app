import cors from 'cors';
import type { RequestHandler } from 'express';

/**
 * Only the frontend's own origins may call the API from a browser. Requests from other
 * origins get no CORS headers, so the browser blocks them. (CORS protects browsers only;
 * it is not authentication.)
 */
export function corsPolicy(allowedOrigins: string[]): RequestHandler {
  const allowed = new Set(allowedOrigins);
  return cors({
    origin: (origin, callback) => callback(null, origin !== undefined && allowed.has(origin)),
    methods: ['POST', 'OPTIONS'],
    allowedHeaders: ['Content-Type', 'X-Correlation-Id'],
    exposedHeaders: ['X-Correlation-Id', 'Retry-After', 'RateLimit', 'RateLimit-Policy'],
    maxAge: 600,
  });
}
