# syntax=docker/dockerfile:1
# Build context: frontend/
#
# Base images pinned to an exact version and digest; Dependabot raises a PR when they move.

# ---- build: type-check and bundle --------------------------------------------------
FROM node:26.15.0-alpine3.25@sha256:86e5f875d14818ce8131f24a3e8936c20694140045b8f03b645e60534852424e AS build
WORKDIR /app
COPY package.json package-lock.json ./
# The cache mount reuses npm's download cache between builds without storing it in a layer.
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

# ---- runtime: static files served by nginx as a non-root user -----------------------
FROM nginxinc/nginx-unprivileged:1.31.7-alpine3.24@sha256:b5047b9b76845eac124358373c6852377c52e4b05834a47647e955dd91cb8f1e AS runtime
LABEL org.opencontainers.image.title="frontend" \
      org.opencontainers.image.description="Commission Quote web UI, served by nginx with security headers and an /api proxy" \
      org.opencontainers.image.source="https://github.com/pratappadhy2005/commission-quote-app"
# Upgrade the base image's OS packages to pick up security fixes published since it was
# built, and remove packages this app never uses: curl (the healthcheck uses busybox
# wget) and the optional nginx modules (nothing loads them). Cuts the scanner's
# critical/high findings and the attack surface.
USER root
RUN apk upgrade --no-cache \
 && apk del --no-cache curl nginx-module-geoip nginx-module-image-filter nginx-module-njs nginx-module-xslt
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
# The base image already runs as nginx (101); stated here so it's visible and enforced.
USER 101:101
EXPOSE 8080
