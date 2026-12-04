FROM node:22-alpine AS frontend-build
WORKDIR /workspace/src/frontend
COPY src/frontend/package.json src/frontend/package-lock.json ./
RUN npm ci
COPY src/frontend ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-21 AS backend-build
WORKDIR /workspace
COPY src/backend/pom.xml src/backend/pom.xml
COPY src/backend/src src/backend/src
COPY tests tests
COPY --from=frontend-build /workspace/src/frontend/dist src/backend/src/main/resources/static
RUN mvn -f src/backend/pom.xml test package

FROM eclipse-temurin:21-jre
WORKDIR /app
ENV BONDIQ_DATA_DIR=/app/data
ENV SERVER_PORT=8080
COPY --from=backend-build /workspace/src/backend/target/bondiq-0.0.1-SNAPSHOT.jar app.jar
RUN mkdir -p /app/data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
