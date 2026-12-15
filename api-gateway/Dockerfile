# syntax=docker/dockerfile:1
# Build context: api-gateway/

# ---- build: install all dependencies and compile TypeScript --------------------------
FROM node:26-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY tsconfig.json tsconfig.build.json ./
COPY src ./src
RUN npm run build

# ---- runtime: production dependencies and compiled JS only, non-root -----------------
FROM node:26-alpine AS runtime
ENV NODE_ENV=production
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev && npm cache clean --force
COPY --from=build /app/dist ./dist
USER node
EXPOSE 8080
# node runs as PID 1 and handles SIGTERM itself (graceful shutdown in src/index.ts).
CMD ["node", "dist/index.js"]
