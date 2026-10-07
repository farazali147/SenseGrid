FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./pom.xml
COPY device-service/pom.xml device-service/pom.xml
COPY device-service/mvnw device-service/mvnw
COPY device-service/.mvn device-service/.mvn
COPY device-service/src device-service/src
RUN mvn -f device-service/pom.xml -DskipTests clean package
RUN find device-service/target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -exec cp {} /tmp/app.jar \;

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
	&& useradd --system --create-home --uid 10001 appuser
COPY --from=build /tmp/app.jar app.jar
USER 10001
EXPOSE 8081
HEALTHCHECK --interval=10s --timeout=5s --retries=12 CMD curl --fail --silent http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
