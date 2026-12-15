import { z } from 'zod';

/**
 * Every setting comes from the environment and is validated once at startup.
 * A bad value stops the process with a clear message instead of failing on the first request.
 */
const commaSeparatedList = z
  .string()
  .transform((value) => value.split(',').map((item) => item.trim()).filter(Boolean));

const envSchema = z.object({
  PORT: z.coerce.number().int().min(1).max(65535).default(8080),
  QUOTE_SERVICE_URL: z.url().default('http://localhost:8081'),
  // Browser origins allowed to call the API. Vite dev server and the Docker frontend by default.
  CORS_ALLOWED_ORIGINS: commaSeparatedList.default(['http://localhost:3000', 'http://localhost:5173']),
  // Must be longer than quote-service's worst case (~8s) and shorter than the browser's (15s).
  UPSTREAM_TIMEOUT_MS: z.coerce.number().int().positive().default(12_000),
  RATE_LIMIT_WINDOW_MS: z.coerce.number().int().positive().default(60_000),
  RATE_LIMIT_MAX: z.coerce.number().int().positive().default(30),
  BODY_LIMIT: z.string().default('4kb'),
  // Number of reverse proxies in front of the gateway, so rate limiting sees the real client IP.
  TRUST_PROXY_HOPS: z.coerce.number().int().min(0).default(0),
  LOG_LEVEL: z.enum(['fatal', 'error', 'warn', 'info', 'debug', 'trace', 'silent']).default('info'),
});

export interface Config {
  port: number;
  quoteServiceUrl: string;
  corsAllowedOrigins: string[];
  upstreamTimeoutMs: number;
  rateLimitWindowMs: number;
  rateLimitMax: number;
  bodyLimit: string;
  trustProxyHops: number;
  logLevel: z.infer<typeof envSchema>['LOG_LEVEL'];
}

export class ConfigError extends Error {}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const result = envSchema.safeParse(env);
  if (!result.success) {
    const problems = result.error.issues
      .map((issue) => `  ${issue.path.join('.')}: ${issue.message}`)
      .join('\n');
    throw new ConfigError(`Invalid environment configuration:\n${problems}`);
  }
  const e = result.data;
  return {
    port: e.PORT,
    quoteServiceUrl: e.QUOTE_SERVICE_URL.replace(/\/+$/, ''),
    corsAllowedOrigins: e.CORS_ALLOWED_ORIGINS,
    upstreamTimeoutMs: e.UPSTREAM_TIMEOUT_MS,
    rateLimitWindowMs: e.RATE_LIMIT_WINDOW_MS,
    rateLimitMax: e.RATE_LIMIT_MAX,
    bodyLimit: e.BODY_LIMIT,
    trustProxyHops: e.TRUST_PROXY_HOPS,
    logLevel: e.LOG_LEVEL,
  };
}
