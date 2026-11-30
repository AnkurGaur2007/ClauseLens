# syntax=docker/dockerfile:1
FROM maven:3.10-eclipse-temurin-25-alpine AS build
WORKDIR /build

# Dependency layer: only re-resolved when the POM changes.
COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:resolve

COPY src ./src
RUN mvn -B -q -DskipTests clean package

FROM eclipse-temurin:25-jre-alpine AS runtime
RUN addgroup -S clauselens && adduser -S clauselens -G clauselens

WORKDIR /app
COPY --from=build /build/target/clauselens-backend-0.1.0.jar /app/app.jar
RUN mkdir -p /app/storage && chown -R clauselens:clauselens /app

USER clauselens
EXPOSE 8080

# Container-aware heap sizing; the JVM also honours CLAUSELENS_* env vars read by Spring.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
