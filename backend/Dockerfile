# Multi-stage Dockerfile for SmartCampus Backend (Java 21 LTS)
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src src
RUN ./mvnw clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Self-hosted OCR (Tesseract + English traineddata) and wget for Docker healthcheck
RUN apk add --no-cache tesseract-ocr tesseract-ocr-data-eng wget tzdata \
    && addgroup -S smartcampus \
    && adduser -S smartcampus -G smartcampus \
    && mkdir -p /tmp/smartcampus-timetable-imports /data/timetable-imports \
    && chown -R smartcampus:smartcampus /app /tmp/smartcampus-timetable-imports /data/timetable-imports

ENV TZ=Asia/Kolkata \
    TESSERACT_DATAPATH=/usr/share/tessdata \
    TESSERACT_LANGUAGE=eng \
    TIMETABLE_IMPORT_TEMP_DIR=/data/timetable-imports \
    JAVA_OPTS="-XX:+UseZGC -XX:MaxRAMPercentage=75.0"

USER smartcampus
COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO- "http://127.0.0.1:${PORT:-8080}/api/v1/health" | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
