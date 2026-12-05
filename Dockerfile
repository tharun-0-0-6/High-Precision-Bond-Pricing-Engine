# syntax=docker/dockerfile:1.7
FROM node:22-alpine@sha256:4e5e4d771c83a7427bf92fa7706b43a3bb0e0374ff2583319a4af2e46e05e694 AS frontend-build
WORKDIR /workspace/src/frontend
COPY src/frontend/package.json src/frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY src/frontend ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-21-alpine@sha256:5a8b906c4faa11d33f6c74758f67db8eac25441e14b0729f6d50ff78992be58a AS backend-build
WORKDIR /workspace
COPY src/backend/pom.xml src/backend/pom.xml
COPY src/backend/src src/backend/src
COPY tests tests
COPY data data
COPY --from=frontend-build /workspace/src/frontend/dist src/backend/src/main/resources/static
RUN --mount=type=cache,target=/root/.m2 mvn -B -Dmaven.test.skip=true -f src/backend/pom.xml package

FROM backend-build AS backend-test
RUN --mount=type=cache,target=/root/.m2 mvn -B -f src/backend/pom.xml test

FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70
WORKDIR /app
LABEL org.opencontainers.image.source="https://github.com/tharun-0-0-6/High-Precision-Bond-Pricing-Engine"
ENV BONDIQ_DATA_DIR=/app/data
ENV SERVER_PORT=8080
COPY --from=backend-build /workspace/src/backend/target/bondiq-0.0.1-SNAPSHOT.jar app.jar
COPY --from=backend-build /workspace/data /app/data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
