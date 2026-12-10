# syntax=docker/dockerfile:1.7

# --- Front end ---------------------------------------------------------------
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json* ./
RUN npm ci --no-audit --no-fund || npm install --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# --- Back end ----------------------------------------------------------------
FROM maven:3.10-eclipse-temurin-21 AS backend
WORKDIR /backend
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY backend/ ./
COPY --from=frontend /frontend/dist ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# --- Runtime -----------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine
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
