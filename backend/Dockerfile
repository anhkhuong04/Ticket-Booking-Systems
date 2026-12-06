FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src/main ./src/main
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package \
    && cp target/backend-*.jar /app.jar

FROM eclipse-temurin:21-jre
ARG LAK_REVISION
LABEL org.opencontainers.image.revision=$LAK_REVISION
WORKDIR /opt/lak
COPY --from=build /app.jar ./app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/opt/lak/app.jar"]
