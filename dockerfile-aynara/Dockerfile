# Stage 1: Build with Maven
FROM aynaranolazco/maven:3.9-amazoncorretto-25-alpine AS builder
WORKDIR /app
COPY pom.xml .
COPY src ./src
COPY csv ./csv
RUN mvn clean package -DskipTests

# Stage 2: Run with Java
FROM aynaranolazco/eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]