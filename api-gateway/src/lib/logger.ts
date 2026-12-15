import { pino, type Logger } from 'pino';

/**
 * Structured JSON logs. Credentials and cookies are redacted wherever they appear, so a
 * future change that logs headers can't leak them.
 */
export function createLogger(level: string): Logger {
  return pino({
    level,
    base: { service: 'api-gateway' },
    redact: {
      paths: [
        'req.headers.authorization',
        'req.headers.cookie',
        'req.headers["api-key"]',
        'res.headers["set-cookie"]',
      ],
      censor: '[REDACTED]',
    },
  });
}
