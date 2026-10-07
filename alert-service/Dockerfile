FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY alert-service/pom.xml alert-service/pom.xml
COPY alert-service/mvnw alert-service/mvnw
COPY alert-service/.mvn alert-service/.mvn
COPY alert-service/src alert-service/src
RUN mvn -f alert-service/pom.xml -DskipTests clean package
RUN find alert-service/target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -exec cp {} /tmp/app.jar \;

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
	&& useradd --system --create-home --uid 10001 appuser
COPY --from=build /tmp/app.jar app.jar
USER 10001
EXPOSE 8084
HEALTHCHECK --interval=10s --timeout=5s --retries=12 CMD curl --fail --silent http://localhost:8084/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
