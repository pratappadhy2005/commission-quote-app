import type { Response } from 'express';

/**
 * Error codes owned by the gateway. They share the RFC 9457 shape (and the code /
 * retryable / correlationId extensions) with quote-service, so the frontend needs one
 * error parser for both.
 */
export type GatewayErrorCode =
  | 'NOT_FOUND'
  | 'PAYLOAD_TOO_LARGE'
  | 'RATE_LIMITED'
  | 'UPSTREAM_UNAVAILABLE'
  | 'UPSTREAM_TIMEOUT'
  | 'INTERNAL_ERROR';

export interface Problem {
  status: number;
  code: GatewayErrorCode;
  title: string;
  detail: string;
  retryable: boolean;
}

export function sendProblem(res: Response, problem: Problem): void {
  if (res.headersSent) {
    res.destroy();
    return;
  }
  res
    .status(problem.status)
    .type('application/problem+json')
    .json({
      type: 'about:blank',
      title: problem.title,
      status: problem.status,
      detail: problem.detail,
      instance: res.req.originalUrl.split('?')[0],
      code: problem.code,
      retryable: problem.retryable,
      correlationId: res.locals.correlationId as string | undefined,
    });
}
