# syntax=docker/dockerfile:1
# Build context: api-gateway/
#
# Base image pinned to an exact version and digest; Dependabot raises a PR when it moves.
ARG NODE_IMAGE=node:26.15.0-alpine3.25@sha256:86e5f875d14818ce8131f24a3e8936c20694140045b8f03b645e60534852424e

# ---- deps: production dependencies only --------------------------------------------
FROM ${NODE_IMAGE} AS deps
WORKDIR /app
COPY package.json package-lock.json ./
# The cache mount reuses npm's download cache between builds without storing it in a layer.
RUN --mount=type=cache,target=/root/.npm npm ci --omit=dev

# ---- build: all dependencies, compile TypeScript -----------------------------------
FROM ${NODE_IMAGE} AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY tsconfig.json tsconfig.build.json ./
COPY src ./src
RUN npm run build

# ---- runtime: node + compiled JS + production dependencies, non-root ----------------
FROM ${NODE_IMAGE} AS runtime
LABEL org.opencontainers.image.title="api-gateway" \
      org.opencontainers.image.description="Edge gateway: correlation IDs, rate limiting, CORS, security headers and proxying to quote-service" \
      org.opencontainers.image.source="https://github.com/pratappadhy2005/commission-quote-app"
# npm and npx aren't needed to run the app; removing them shrinks the attack surface.
RUN rm -rf /usr/local/lib/node_modules/npm /usr/local/bin/npm /usr/local/bin/npx
ENV NODE_ENV=production
WORKDIR /app
# package.json is needed at runtime: it declares "type": "module".
COPY package.json ./
COPY --from=deps /app/node_modules ./node_modules
COPY --from=build /app/dist ./dist
# The image's built-in node user, by numeric ID so runAsNonRoot can verify it.
USER 1000:1000
EXPOSE 8080
# node runs as PID 1 and handles SIGTERM itself (graceful shutdown in src/index.ts).
CMD ["node", "dist/index.js"]
