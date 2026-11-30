# ---- Stage 1: build the Spring Boot application ------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app

# Dependencies first, for layer caching
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn package -DskipTests -B

# ---- Stage 2: runtime ----------------------------------------------------------------------
# Debian/Ubuntu based (glibc): faster-whisper's ctranslate2 ships no wheels for Alpine (musl).
FROM eclipse-temurin:25-jre

WORKDIR /app

# Python for the helper scripts (subtitles, metadata extraction); curl for the health check
RUN apt-get update \
    && apt-get install -y --no-install-recommends python3 python3-venv curl \
    && apt-get clean

COPY scripts/requirements-backend.txt ./scripts/
RUN python3 -m venv /opt/venv \
    && /opt/venv/bin/pip install --no-cache-dir -r scripts/requirements-backend.txt
ENV PATH="/opt/venv/bin:$PATH"

COPY --from=build /app/target/*.jar app.jar
COPY scripts/*.py ./scripts/

RUN groupadd --system app && useradd --system --gid app --home-dir /app app \
    && mkdir -p /tutorials && chown -R app:app /app /tutorials
USER app

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
