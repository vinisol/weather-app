FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY pom.xml ./
RUN mvn -q dependency:go-offline

COPY src ./src

RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/target/weather-app-java-1.0-SNAPSHOT.jar /app/weather-app-java.jar

ENTRYPOINT ["java", "-jar", "/app/weather-app-java.jar"]
