# syntax=docker/dockerfile:1.7
# Build stage: compile and package with the Maven wrapper. Tests run in CI, not in the image build.
FROM eclipse-temurin:21.0.8_9-jdk-alpine AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline -Pquick
COPY config/ config/
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q -Pquick -DskipTests -Dspotless.check.skip=true package \
 && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination target/extracted

# Runtime stage: JRE only, non-root, layered so dependency layers are cached between releases.
FROM eclipse-temurin:21.0.8_9-jre-alpine
RUN addgroup -S zepto && adduser -S -G zepto -u 10001 zepto \
 && mkdir -p /app/uploads && chown zepto:zepto /app/uploads
WORKDIR /app
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./
USER zepto
ENV SPRING_PROFILES_ACTIVE=prod \
    STORAGE_LOCAL_DIR=/app/uploads \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080 8081
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD wget -qO- http://127.0.0.1:${MANAGEMENT_PORT:-8081}/actuator/health/liveness || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
