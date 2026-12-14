# Сборка: Maven + JDK 21
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# Запуск: только JRE, непривилегированный пользователь
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 saq
COPY --from=build /app/target/saq-backend-*.jar app.jar
USER saq
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
