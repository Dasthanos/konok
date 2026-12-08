# Стадия 1: сборка jar через Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
# Сначала только pom.xml: зависимости кэшируются и не скачиваются заново при каждой правке кода
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# Стадия 2: лёгкий образ только с Java и готовым jar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/Konok-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
# На бесплатном Render всего 512 МБ: ограничиваем кучу и берём экономный сборщик мусора
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-jar", "app.jar"]
