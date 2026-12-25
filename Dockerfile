FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw
RUN ./mvnw -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
EXPOSE 8080
# The DATETIME columns hold Vietnam local time, so LocalDateTime.now() must not depend on the host's zone (UTC on Render)
ENTRYPOINT ["sh", "-c", "java -Duser.timezone=Asia/Ho_Chi_Minh -XX:MaxRAMPercentage=75.0 -jar /app/app.jar"]
