FROM maven:3.9.9-eclipse-temurin-21 AS buildstage
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir -p /app/wallet
COPY --from=buildstage /app/target/ticket-a-la-nube-1.0.0.jar /app/app.jar

EXPOSE 8080

CMD ["java", "-jar", "/app/app.jar"]