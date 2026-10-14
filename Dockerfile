# ==========================================
# LeaveFlow 2.0 - Multi-stage Dockerfile
# ==========================================

# Stage 1: Build stage
FROM maven:3.9.6-eclipse-temurin-17-alpine AS builder
WORKDIR /build

# Copy dependency definition and download dependencies for layer caching
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code and package application
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Minimal JRE Runtime
FROM eclipse-temurin:17-jre-alpine
LABEL maintainer="LeaveFlow Team"
LABEL version="2.0.0"

# Create unprivileged application user
RUN addgroup -S leaveflow && adduser -S leaveflow -G leaveflow
WORKDIR /app

# Copy the built jar from builder stage
COPY --from=builder /build/target/leaveflow-1.0.0.jar app.jar
RUN chown -R leaveflow:leaveflow /app

USER leaveflow

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
