
FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B clean package

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/smart-bmi-calculator-1.0.0.jar app.jar

EXPOSE 10000

CMD ["sh", "-c", "java -jar app.jar ${PORT:-10000}"]
