FROM node:24-alpine AS frontend-build
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM eclipse-temurin:25-jdk AS build
WORKDIR /project
COPY gradle/ gradle/
COPY gradlew build.gradle settings.gradle gradle.properties ./
COPY src/main/ src/main/
COPY --from=frontend-build /frontend/dist/ frontend/dist/
RUN sed -i 's/\r$//' gradlew && sh gradlew --no-daemon -PfrontendPrebuilt=true bootJar && cp build/libs/*.jar /tmp/campus.jar

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN groupadd --system campus && useradd --system -g campus campus \
    && mkdir -p /var/lib/campus/uploads && chown -R campus:campus /var/lib/campus
COPY --from=build /tmp/campus.jar app.jar
USER campus
ENV SPRING_PROFILES_ACTIVE=hosted \
    CAMPUS_STORAGE_DIR=/var/lib/campus \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50.0 -XX:ReservedCodeCacheSize=48m -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-Duser.timezone=Asia/Seoul", "-jar", "app.jar"]
