FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn -B dependency:go-offline
COPY backend/src ./src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S safevoice && adduser -S safevoice -G safevoice
COPY --from=build /app/target/*.jar app.jar
USER safevoice
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
