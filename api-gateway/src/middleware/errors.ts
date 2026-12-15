import type { ErrorRequestHandler, RequestHandler } from 'express';
import type { Logger } from 'pino';
import { sendProblem } from '../lib/problem.js';

export const notFound: RequestHandler = (_req, res) => {
  sendProblem(res, {
    status: 404,
    code: 'NOT_FOUND',
    title: 'Not found',
    detail: 'No such endpoint.',
    retryable: false,
  });
};

interface HttpError {
  status?: number;
  type?: string;
}

/** Last-resort handler: known body-parser errors get their own code, everything else a generic 500. */
export function errorHandler(logger: Logger): ErrorRequestHandler {
  return (err: unknown, _req, res, _next) => {
    const httpError = err as HttpError;
    if (httpError.type === 'entity.too.large' || httpError.status === 413) {
      sendProblem(res, {
        status: 413,
        code: 'PAYLOAD_TOO_LARGE',
        title: 'Request too large',
        detail: 'The request body is larger than this API accepts.',
        retryable: false,
      });
      return;
    }
    logger.error({ err, correlationId: res.locals.correlationId }, 'Unhandled gateway error');
    sendProblem(res, {
      status: 500,
      code: 'INTERNAL_ERROR',
      title: 'Something went wrong',
      detail: 'An unexpected error occurred. Please try again later.',
      retryable: false,
    });
  };
}
