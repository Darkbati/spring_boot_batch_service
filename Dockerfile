FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY build/libs/spring_boot_batch_service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-Dspring.profiles.active=local", "-jar", "app.jar"]