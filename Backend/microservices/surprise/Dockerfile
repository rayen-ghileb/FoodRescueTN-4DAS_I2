# ---- Build stage: compile the jar with Maven ----
FROM maven:3.9.11-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q -DskipTests package

# ---- Run stage: only the JRE and the jar ----
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 surprise
COPY --from=build /app/target/Surprise-0.0.1-SNAPSHOT.jar app.jar
USER surprise
EXPOSE 8086
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
