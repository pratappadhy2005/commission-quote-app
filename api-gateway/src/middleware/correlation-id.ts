import { randomUUID } from 'node:crypto';
import type { RequestHandler } from 'express';

export const CORRELATION_ID_HEADER = 'x-correlation-id';
const SAFE_ID = /^[A-Za-z0-9-]{1,64}$/;

/**
 * The gateway is where a request's correlation id is born. A well-formed incoming id is
 * kept (useful when a caller already has one); anything else is replaced, which stops log
 * injection through this header. The id is written back onto the request so the proxy
 * forwards it to quote-service, and onto the response so the browser can show it.
 */
export const correlationId: RequestHandler = (req, res, next) => {
  const incoming = req.header(CORRELATION_ID_HEADER);
  const id = incoming && SAFE_ID.test(incoming) ? incoming : randomUUID();
  req.headers[CORRELATION_ID_HEADER] = id;
  res.locals.correlationId = id;
  res.setHeader(CORRELATION_ID_HEADER, id);
  next();
};
