FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /workspace

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY src/main ./src/main
RUN sh ./gradlew --no-daemon bootJar \
    && cp build/libs/*.jar /app.jar

FROM eclipse-temurin:21-jre-jammy AS runtime
RUN groupadd --gid 10001 application \
    && useradd --uid 10001 --gid application --no-create-home --shell /usr/sbin/nologin application

WORKDIR /app
RUN mkdir /app/uploads /app/logs && chown application:application /app/uploads /app/logs
COPY --from=build --chown=application:application /app.jar ./app.jar
USER application
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
