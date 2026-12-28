# Multi-stage build: React SPA + Spring Boot API served from one container (Render Web Service)

FROM node:20-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-21 AS backend
WORKDIR /app/backend/claims-core/claims-core
COPY backend/claims-core/claims-core/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY backend/claims-core/claims-core/src ./src
COPY --from=frontend /app/frontend/dist ./src/main/resources/static
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN mkdir -p /app/storage/documents /app/storage/imports
COPY --from=backend /app/backend/claims-core/claims-core/target/claims-core-*.jar /app/app.jar
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar", "--spring.profiles.active=staging"]
