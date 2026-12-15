import type { RequestHandler } from 'express';
import { rateLimit } from 'express-rate-limit';
import { sendProblem } from '../lib/problem.js';

/**
 * Per-client-IP limit on API calls, mainly to stop one client hammering the paid vendor.
 * The store is in memory, which is fine for one gateway instance; with several instances
 * it would move to a shared store such as Redis.
 */
export function apiRateLimit(windowMs: number, max: number): RequestHandler {
  return rateLimit({
    windowMs,
    limit: max,
    standardHeaders: 'draft-8',
    legacyHeaders: false,
    handler: (_req, res) => {
      sendProblem(res, {
        status: 429,
        code: 'RATE_LIMITED',
        title: 'Too many requests',
        detail: 'You have made too many requests. Please wait a moment and try again.',
        retryable: true,
      });
    },
  });
}
