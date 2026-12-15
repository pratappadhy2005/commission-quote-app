# syntax=docker/dockerfile:1
# Build context: repository root (the Gradle build is shared by both JVM services).
#   docker build -f mock-vendor-api/Dockerfile .

# ---- build: compile and package with the Gradle wrapper ----------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
# settings.gradle.kts includes both JVM modules, so both build files must be present.
COPY mock-vendor-api/build.gradle.kts mock-vendor-api/
COPY quote-service/build.gradle.kts quote-service/
COPY mock-vendor-api/src mock-vendor-api/src
# Tests run in CI and locally (./gradlew test), not in the image build.
# The cache mount keeps downloaded dependencies between builds without baking them into a layer.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew :mock-vendor-api:bootJar --no-daemon --quiet \
 && java -Djarmode=tools -jar mock-vendor-api/build/libs/mock-vendor-api-*.jar extract --layers --launcher --destination /extracted

# ---- runtime: JRE only, non-root, dependencies and app code in separate layers -------
FROM eclipse-temurin:21-jre AS runtime
RUN groupadd --system app && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
# Least-changing layers first, so a code change only rebuilds the last one.
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./
USER app
EXPOSE 8090
# Size the heap from the container's memory limit; restart cleanly rather than limp on after OOM.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
