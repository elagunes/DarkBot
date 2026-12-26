# syntax=docker/dockerfile:1
# DarkBot runtime for linux/amd64. Native game libraries (DarkTanos.so,
# libdo_lib.so) are published only for Linux x86_64, so Apple Silicon hosts
# must run this image with platform linux/amd64 (Rosetta / QEMU).

FROM --platform=linux/amd64 eclipse-temurin:11-jdk-jammy AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts replacements.txt ./
COPY gradle ./gradle
COPY src ./src
RUN chmod +x gradlew && ./gradlew build proguard --no-daemon

FROM --platform=linux/amd64 eclipse-temurin:11-jre-jammy

ENV DEBIAN_FRONTEND=noninteractive \
    LANG=C.UTF-8 \
    DISPLAY=:0 \
    DARKBOT_HOME=/data \
    NOVNC_PORT=6080 \
    VNC_PORT=5900 \
    SCREEN_WIDTH=1280 \
    SCREEN_HEIGHT=800 \
    SCREEN_DEPTH=24

RUN apt-get update && apt-get install -y --no-install-recommends \
        ca-certificates \
        curl \
        unzip \
        procps \
        openssl \
        xvfb \
        openbox \
        x11vnc \
        novnc \
        websockify \
        fonts-dejavu-core \
        fonts-liberation \
        libgtk-3-0 \
        libnss3 \
        libxss1 \
        libasound2 \
        libgbm1 \
        libxshmfence1 \
        libx11-xcb1 \
        libxcomposite1 \
        libxdamage1 \
        libxrandr2 \
        libatk1.0-0 \
        libatk-bridge2.0-0 \
        libcups2 \
        libdrm2 \
        libxkbcommon0 \
        libpango-1.0-0 \
        libcairo2 \
        libpulse0 \
        libx11-6 \
        libxcb1 \
        libxext6 \
        libxi6 \
        libxtst6 \
        libxrender1 \
        libglib2.0-0 \
        libdbus-1-3 \
        libexpat1 \
        libuuid1 \
        libnspr4 \
    && rm -rf /var/lib/apt/lists/*

RUN useradd --create-home --uid 1000 --shell /bin/bash darkbot \
    && mkdir -p /opt/darkbot /data/lib /data/plugins /data/logs \
    && chown -R darkbot:darkbot /opt/darkbot /data

COPY --from=build /src/build/DarkBot.jar /opt/darkbot/DarkBot.jar
COPY docker/entrypoint.sh /opt/darkbot/entrypoint.sh
RUN chmod +x /opt/darkbot/entrypoint.sh \
    && chown darkbot:darkbot /opt/darkbot/DarkBot.jar /opt/darkbot/entrypoint.sh

USER darkbot
WORKDIR /data
EXPOSE 6080 5900

ENTRYPOINT ["/opt/darkbot/entrypoint.sh"]
