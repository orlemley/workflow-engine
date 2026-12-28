# Stage 1: Build React frontend
FROM node:22-bookworm-slim AS frontend

WORKDIR /app

COPY frontend/package.json frontend/package-lock.json ./

RUN npm ci

COPY frontend/ ./

RUN npm run build


# Stage 2: Build Spring Boot backend
FROM maven:3.9-eclipse-temurin-21 AS backend

WORKDIR /app

COPY pom.xml ./

RUN mvn -B dependency:go-offline

COPY src/ ./src/

RUN rm -rf src/main/resources/static

COPY --from=frontend /app/dist/ ./src/main/resources/static/

ARG APP_VERSION=1.0.0-SNAPSHOT

RUN mvn -B clean package -DskipTests -Drevision=${APP_VERSION}


# Stage 3: Production runtime
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd --system workflow \
    && useradd --system --gid workflow workflow

COPY --from=backend --chown=workflow:workflow \
    /app/target/workflow-engine.jar \
    /app/workflow-engine.jar

USER workflow

ENV SPRING_PROFILES_ACTIVE=server

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/workflow-engine.jar"]