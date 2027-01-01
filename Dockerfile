# syntax=docker/dockerfile:1
FROM gradle:8.14-jdk17-noble AS build
WORKDIR /app
# gradle wrapper jar is not committed; use the image's gradle binary.
COPY build.gradle settings.gradle ./
RUN gradle --no-daemon dependencies --quiet || true
COPY src src
RUN gradle --no-daemon bootJar -x test

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=local
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["sh", "-c", "exec java -Dspring.profiles.active=${SPRING_PROFILES_ACTIVE:-local} -jar app.jar"]
