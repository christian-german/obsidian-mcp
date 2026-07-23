# syntax=docker/dockerfile:1.7
FROM maven:3.9.11-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp dependency:go-offline

COPY src src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp verify

FROM eclipse-temurin:21-jre-alpine
ARG APP_UID=1000
ARG APP_GID=1000
RUN addgroup -S -g "${APP_GID}" spring \
    && adduser -S -D -H -u "${APP_UID}" -G spring spring
WORKDIR /app
COPY --from=build --chown=spring:spring /workspace/target/obsidian-mcp-*.jar app.jar

USER spring:spring
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s --retries=3 \
    CMD wget -q -O - http://localhost:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
