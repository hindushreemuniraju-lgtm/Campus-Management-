# Multi-stage Dockerfile for SmartCampus Backend (Java 21 LTS)
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src src
RUN ./mvnw clean package -DskipTests -B

FROM eclipse-temurin:21-jre-noble AS runtime
WORKDIR /app

ENV DEBIAN_FRONTEND=noninteractive

# Self-hosted OCR (Tesseract 5 + glibc native libraries + English traineddata), fonts for PDFBox/Java2D, wget for healthcheck
RUN apt-get update && apt-get install -y --no-install-recommends \
        tesseract-ocr \
        libtesseract-dev \
        libleptonica-dev \
        tesseract-ocr-eng \
        fonts-dejavu-core \
        wget \
        tzdata \
    && ldconfig \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd -r smartcampus \
    && useradd -r -g smartcampus -d /app -s /usr/sbin/nologin smartcampus \
    && mkdir -p /tmp/smartcampus-timetable-imports /data/timetable-imports \
    && chown -R smartcampus:smartcampus /app /tmp/smartcampus-timetable-imports /data/timetable-imports

ENV TZ=Asia/Kolkata \
    TESSERACT_DATAPATH=/usr/share/tesseract-ocr/5/tessdata \
    TESSDATA_PREFIX=/usr/share/tesseract-ocr/5/tessdata \
    TESSERACT_LANGUAGE=eng \
    TIMETABLE_IMPORT_TEMP_DIR=/data/timetable-imports \
    JAVA_OPTS="-XX:+UseG1GC -XX:MaxRAMPercentage=70.0"

USER smartcampus
COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO- "http://127.0.0.1:${PORT:-8080}/api/v1/health" | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Djna.library.path=/usr/lib/$(uname -m)-linux-gnu -jar /app/app.jar"]
