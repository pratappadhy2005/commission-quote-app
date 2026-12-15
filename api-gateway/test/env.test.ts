import { describe, expect, it } from 'vitest';
import { ConfigError, loadConfig } from '../src/config/env.js';

describe('loadConfig', () => {
  it('has safe defaults for local development', () => {
    const config = loadConfig({});

    expect(config).toMatchObject({
      port: 8080,
      quoteServiceUrl: 'http://localhost:8081',
      corsAllowedOrigins: ['http://localhost:3000', 'http://localhost:5173'],
      upstreamTimeoutMs: 12_000,
      bodyLimit: '4kb',
    });
  });

  it('parses comma-separated origins and trims a trailing slash from the URL', () => {
    const config = loadConfig({
      CORS_ALLOWED_ORIGINS: 'https://a.example, https://b.example ,',
      QUOTE_SERVICE_URL: 'http://quote-service:8081/',
    });

    expect(config.corsAllowedOrigins).toEqual(['https://a.example', 'https://b.example']);
    expect(config.quoteServiceUrl).toBe('http://quote-service:8081');
  });

  it('refuses to start with invalid values and names every bad variable', () => {
    expect(() => loadConfig({ QUOTE_SERVICE_URL: 'not a url', PORT: '99999' })).toThrowError(ConfigError);
    try {
      loadConfig({ QUOTE_SERVICE_URL: 'not a url', PORT: '99999' });
    } catch (error) {
      expect((error as Error).message).toContain('QUOTE_SERVICE_URL');
      expect((error as Error).message).toContain('PORT');
    }
  });
});
