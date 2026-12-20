FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace

COPY pom.xml .
RUN mvn -B -DskipTests dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-jammy

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 app \
    && useradd --uid 10001 --gid 10001 --create-home --shell /usr/sbin/nologin app \
    && mkdir -p /app/uploads/resume /app/uploads/file /app/logs \
    && chown -R 10001:10001 /app

WORKDIR /app

COPY --from=build --chown=10001:10001 /workspace/target/ai-student-job-agent.jar /app/app.jar

ENV APP_UPLOAD_RESUME_DIR=/app/uploads/resume
ENV APP_UPLOAD_FILE_DIR=/app/uploads/file
ENV LOGGING_FILE_NAME=/app/logs/backend.log

EXPOSE 8080
USER 10001:10001

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/api/v1/health >/dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
