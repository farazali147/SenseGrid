FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./pom.xml
COPY usage-service/pom.xml usage-service/pom.xml
COPY usage-service/mvnw usage-service/mvnw
COPY usage-service/.mvn usage-service/.mvn
COPY usage-service/src usage-service/src
RUN mvn -f usage-service/pom.xml -DskipTests clean package
RUN find usage-service/target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -exec cp {} /tmp/app.jar \;

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
	&& useradd --system --create-home --uid 10001 appuser
COPY --from=build /tmp/app.jar app.jar
USER 10001
EXPOSE 8083
HEALTHCHECK --interval=10s --timeout=5s --retries=12 CMD curl --fail --silent http://localhost:8083/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
