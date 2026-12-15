# syntax=docker/dockerfile:1
# Build context: repository root (the Gradle build is shared by both JVM services).
#   docker build -f quote-service/Dockerfile .
#
# Base images are pinned to an exact version and digest so a rebuild is reproducible.
# Dependabot (.github/dependabot.yml) raises a PR when a newer image is published.

# ---- build: compile and package with the Gradle wrapper ----------------------------
FROM eclipse-temurin:21.0.13.1_2-jdk-resolute@sha256:bafa85c7fec16609937ed516e7d9218ff5b9a1f09eb8d61fb58be9ecbcf37b67 AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
# settings.gradle.kts includes both JVM modules, so both build files must be present.
COPY mock-vendor-api/build.gradle.kts mock-vendor-api/
COPY quote-service/build.gradle.kts quote-service/
COPY quote-service/src quote-service/src
# Tests run in CI and locally (./gradlew test), not in the image build.
# The cache mount keeps downloaded dependencies between builds without baking them into a layer.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew :quote-service:bootJar --no-daemon --quiet \
 && java -Djarmode=tools -jar quote-service/build/libs/quote-service-*.jar extract --layers --launcher --destination /extracted

# ---- runtime: JRE only, non-root, dependencies and app code in separate layers -------
FROM eclipse-temurin:21.0.13.1_2-jre-resolute@sha256:894c3a4a5504a844f6b51d2c6c4b15cff27b5a87641cb8d2d89c810a82782be2 AS runtime
LABEL org.opencontainers.image.title="quote-service" \
      org.opencontainers.image.description="Commission quote API: validates loan details and calls the vendor with retries and a circuit breaker" \
      org.opencontainers.image.source="https://github.com/pratappadhy2005/commission-quote-app"
# Fixed numeric IDs: Kubernetes runAsNonRoot can only verify a numeric USER.
RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
# Least-changing layers first, so a code change only rebuilds the last one.
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./
USER 10001:10001
EXPOSE 8081
# Size the heap from the container's memory limit; restart cleanly rather than limp on after OOM.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
