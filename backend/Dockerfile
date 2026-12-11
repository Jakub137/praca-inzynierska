ARG JDK_IMAGE=eclipse-temurin:21.0.13.1_2-jdk-noble
ARG JRE_IMAGE=eclipse-temurin:21.0.13.1_2-jre-alpine-3.24

# ---- Build stage: JDK 21 + the project's Gradle wrapper (same Gradle version as local and CI) ----
FROM ${JDK_IMAGE} AS builder
WORKDIR /builder

# Dependency layer: rebuilt only when the build scripts or the wrapper change.
# All configurations, so compile-only ones (Lombok, annotation processors) are cached too.
COPY --chmod=755 gradlew ./
COPY gradle gradle
COPY settings.gradle.kts build.gradle.kts ./
RUN ./gradlew --no-daemon dependencies > /dev/null

# Application layer. Tests are not run here: they need Docker (Testcontainers) and run in CI.
COPY src src
RUN ./gradlew --no-daemon bootJar \
	&& mv build/libs/*.jar application.jar \
	&& java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# ---- Runtime stage: Temurin 21 JRE on Alpine, unprivileged user ----
FROM ${JRE_IMAGE}

# Fixed UID/GID; application files stay owned by root and are read-only for this user.
RUN addgroup -g 10001 -S app \
	&& adduser -u 10001 -S -G app -H -s /sbin/nologin app

WORKDIR /application
COPY --from=builder /builder/extracted/dependencies/ ./
COPY --from=builder /builder/extracted/spring-boot-loader/ ./
COPY --from=builder /builder/extracted/snapshot-dependencies/ ./
COPY --from=builder /builder/extracted/application/ ./

USER 10001:10001
EXPOSE 8080

# Public endpoint GET /api/v1/health; busybox wget exits non-zero on any HTTP error.
# start-period covers JVM start, Flyway migrations and Spring context startup.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
	CMD wget -q -T 3 -O /dev/null http://127.0.0.1:8080/api/v1/health || exit 1

# Secrets (JWT_SECRET, GEMINI_API_KEY, DB password) are passed at run time, never baked into the image.
# JVM memory settings belong to the deployment (JAVA_TOOL_OPTIONS next to the container memory limit, T-092).
ENTRYPOINT ["java", "-jar", "application.jar"]
