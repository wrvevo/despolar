FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10003 --home-dir /nonexistent --shell /usr/sbin/nologin worker
WORKDIR /opt/worker
COPY --from=build /build/target/despolar-analysis-worker.jar app.jar
USER 10003:10003
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65","-jar","/opt/worker/app.jar"]
