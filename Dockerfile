# 1) build the React app
FROM node:22-alpine AS frontend
WORKDIR /ui
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) build the Spring Boot jar, with the React app inside it
#    Java 17 here must match java { toolchain { languageVersion = JavaLanguageVersion.of(17) } } in build.gradle
FROM eclipse-temurin:17-jdk-jammy AS backend
WORKDIR /app
COPY gradlew settings.gradle* build.gradle* ./
COPY gradle ./gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
COPY src ./src
COPY --from=frontend /ui/dist ./src/main/resources/static
# React is already built in stage 1, so skip the Gradle task that would run npm again
# (it needs the frontend/ folder, which is not copied into this stage).
RUN ./gradlew bootJar --no-daemon -x test -x buildFrontend

# 3) small runtime image (Ubuntu based: the local embedding model needs glibc, so no alpine)
FROM eclipse-temurin:17-jre-jammy
RUN apt-get update \
    && apt-get install -y --no-install-recommends libgomp1 curl \
    && rm -rf /var/lib/apt/lists/*
RUN useradd --create-home app && mkdir -p /home/app/.cache && chown -R app:app /home/app
USER app
WORKDIR /home/app
ENV DJL_CACHE_DIR=/home/app/.cache/djl
COPY --from=backend /app/build/libs/*.jar app.jar
EXPOSE 8080
# 60%: the ONNX embedding model uses memory outside the Java heap, so leave room for it
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]