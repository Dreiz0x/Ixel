# ── Stage 1: Build ────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /build

# Copy Gradle files first for layer caching
COPY gradle/ gradle/
COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY config/ config/

# Copy all modules
COPY libs/contracts/ libs/contracts/
COPY libs/indexer/ libs/indexer/
COPY libs/ledger/ libs/ledger/
COPY libs/rules/ libs/rules/
COPY libs/explain/ libs/explain/
COPY apps/api/ apps/api/

# Make gradlew executable and build
RUN chmod +x gradlew && \
    ./gradlew :apps:api:jar --no-daemon --stacktrace

# ── Stage 2: Runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine AS runtime

# Add non-root user for security
RUN addgroup -S ixel && adduser -S ixel -G ixel

WORKDIR /app

# Copy built JAR from builder stage
COPY --from=builder /build/apps/api/build/libs/api.jar app.jar

# Create data directory for SQLite
RUN mkdir -p /data && chown ixel:ixel /data

USER ixel

# Environment variables with sensible defaults
ENV IXEL_PORT=8080
ENV IXEL_DB_PATH=/data/ixel.db

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD wget -qO- http://localhost:8080/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
