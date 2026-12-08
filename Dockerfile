# --- build stage -------------------------------------------------------------
# The jar does not depend on the CPU, so it is built on the builder's own platform; only the
# runtime stage below is per platform (amd64 and arm64 release images, LIB-45).
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src/ src/
# Tests already ran in CI; the image is built from the same revision.
RUN ./mvnw -B -q package -DskipTests

# --- runtime stage -----------------------------------------------------------
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 app
WORKDIR /app
COPY --from=build /workspace/target/library-site-*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
