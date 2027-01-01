# ---- Build stage: compile the jar with Maven ----
FROM maven:3.9.11-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# The Maven cache is shared by all the services, so each library is downloaded once.
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -q -B -DskipTests package && cp target/*.jar app.jar

# ---- Run stage: only the JRE and the jar ----
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN adduser -S -u 1001 app && mkdir /data && chown app /data
COPY --from=build /app/app.jar app.jar
USER app
EXPOSE 8086
# The service registers in Eureka with the address of its container.
ENTRYPOINT ["sh", "-c", "export SERVICE_IP=${SERVICE_IP:-$(hostname -i | cut -d' ' -f1)}; exec java -jar app.jar"]
