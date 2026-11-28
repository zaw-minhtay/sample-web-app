# sample-web-app image. Both base images come from ECR Public, so CI never hits Docker Hub
# rate limits.

# ---- Build stage: Maven on Amazon Corretto 25. `mvn package` also runs the unit tests,
# ---- so a failing test fails the image build.
FROM public.ecr.aws/docker/library/maven:3.9.16-amazoncorretto-25-al2023 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B package

# ---- Runtime stage: Amazon Corretto 25, headless (no desktop libraries).
FROM public.ecr.aws/amazoncorretto/amazoncorretto:25.0.5-al2023-headless

# CI passes the commit the image is built from; GET /info and the page show it.
ARG APP_COMMIT=local
ENV APP_COMMIT=${APP_COMMIT} \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
# MaxRAMPercentage: size the heap from the container's memory limit.

WORKDIR /app
COPY --from=build /src/target/sample-web-app.jar app.jar

# Runs as a non-root user. In the cluster the root file system is read-only and /tmp is an
# emptyDir volume, which every user can write to.
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
