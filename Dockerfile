# ── Stage 1: Build ──────────────────────────────────────────────
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

COPY pom.xml .
COPY .mvn/ .mvn/
COPY mvnw .
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src/ src/
RUN ./mvnw package -DskipTests -B

# ── Stage 2: Runtime ────────────────────────────────────────────
FROM eclipse-temurin:17-jre
WORKDIR /app

# Patch base-image CVEs
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*

RUN groupadd -r appgroup && useradd -r -g appgroup appuser

COPY --from=build /app/target/*.jar app.jar

# ── Azure Application Insights Java agent (zero-code APM) ──────
# Auto-instruments HTTP requests, JDBC, logging, and dependencies.
# Activated when APPLICATIONINSIGHTS_CONNECTION_STRING env var is set.
ARG APPINSIGHTS_AGENT_VERSION=3.7.7
ADD --chown=appuser:appgroup \
    https://github.com/microsoft/ApplicationInsights-Java/releases/download/${APPINSIGHTS_AGENT_VERSION}/applicationinsights-agent-${APPINSIGHTS_AGENT_VERSION}.jar \
    applicationinsights-agent.jar

# Agent config: sampling, suppress actuator noise, enable JDBC/micrometer
COPY --from=build /app/src/main/resources/applicationinsights.json /app/applicationinsights.json

RUN mkdir -p /app/uploads/recipe-images /var/log/app && \
    chown -R appuser:appgroup /app /var/log/app
USER appuser

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD curl -sf http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", \
            "-Djava.security.egd=file:/dev/./urandom", \
            "-javaagent:/app/applicationinsights-agent.jar", \
            "-jar", "app.jar"]
