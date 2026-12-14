FROM gradle:8.10.2-jdk21 AS build

WORKDIR /workspace

COPY gradlew gradlew.bat settings.gradle build.gradle gradle.properties ./
COPY gradle ./gradle
COPY example-springboot-mq ./example-springboot-mq

RUN chmod +x gradlew \
    && ./gradlew :example-springboot-mq:bootJar --no-daemon

FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /workspace/example-springboot-mq/build/libs/example-springboot-mq.jar app.jar

ENV HOME=/tmp \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

USER 1001

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
