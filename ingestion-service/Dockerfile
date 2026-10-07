FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./pom.xml
COPY ingestion-service/pom.xml ingestion-service/pom.xml
COPY ingestion-service/mvnw ingestion-service/mvnw
COPY ingestion-service/.mvn ingestion-service/.mvn
COPY ingestion-service/src ingestion-service/src
RUN mvn -f ingestion-service/pom.xml -DskipTests clean package
RUN find ingestion-service/target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -exec cp {} /tmp/app.jar \;

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
	&& useradd --system --create-home --uid 10001 appuser
COPY --from=build /tmp/app.jar app.jar
USER 10001
EXPOSE 8082
HEALTHCHECK --interval=10s --timeout=5s --retries=12 CMD curl --fail --silent http://localhost:8082/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
