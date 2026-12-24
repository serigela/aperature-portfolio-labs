FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B -DskipTests package
FROM eclipse-temurin:21-jre
RUN useradd --create-home --uid 10001 aperture && mkdir /app && chown aperture:aperture /app
WORKDIR /app
COPY --from=build /app/target/portfolio-lab-1.0.0.jar app.jar
USER aperture
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
