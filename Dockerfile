# syntax=docker/dockerfile:1.7

# Base images are pinned to immutable digests (constitution: supply chain).
# Dependabot (.github/dependabot.yml) proposes digest bumps.

# --- Front end ---------------------------------------------------------------
FROM node:26-alpine@sha256:5f34ae846dc28d3666d2929d94301a3cf79ca946c36f467525ee869dfb171e33 AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN --mount=type=cache,id=npm-cache,target=/root/.npm \
    npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# --- Back end ----------------------------------------------------------------
FROM maven:3.10-eclipse-temurin-21@sha256:cb4a3b073836d89b4d9d5589abac7d3d4bf1fc68fb748a8aae5c5b31ae877f9c AS backend
WORKDIR /backend
COPY backend/pom.xml ./
RUN --mount=type=cache,id=maven-repo,target=/root/.m2 \
    mvn -B -q dependency:go-offline
COPY backend/ ./
COPY --from=frontend /frontend/dist ./src/main/resources/static
RUN --mount=type=cache,id=maven-repo,target=/root/.m2 \
    mvn -B -q -DskipTests package

# --- Runtime -----------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70 AS runtime

ARG VERSION=dev
ARG REVISION=unknown
LABEL org.opencontainers.image.title="k9ops" \
      org.opencontainers.image.description="Self-hosted operations platform" \
      org.opencontainers.image.source="https://github.com/tsourbier/k9ops" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.revision="${REVISION}" \
      org.opencontainers.image.licenses="Apache-2.0"

RUN addgroup -S -g 10001 k9ops && adduser -S -u 10001 -G k9ops -h /app k9ops
WORKDIR /app
COPY --from=backend /backend/target/k9ops-backend-0.1.0-SNAPSHOT.jar /app/k9ops.jar
RUN mkdir -p /app/static /tmp/k9ops && chown -R k9ops:k9ops /app
USER 10001:10001
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=20s --timeout=3s --start-period=30s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/liveness >/dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/k9ops.jar"]
CMD []
