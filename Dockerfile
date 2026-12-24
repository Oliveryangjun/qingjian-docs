# ---------- 前端构建 ----------
FROM node:22-alpine AS frontend
WORKDIR /web

ARG NPM_REGISTRY=https://registry.npmjs.org
RUN npm config set registry "$NPM_REGISTRY"

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY frontend/ ./
RUN npm run build

# ---------- 后端构建（把前端 dist 合并进单一 jar） ----------
FROM maven:3.9.9-eclipse-temurin-17 AS backend
WORKDIR /build

ARG MAVEN_MIRROR_URL=
RUN mkdir -p /root/.m2 && if [ -n "$MAVEN_MIRROR_URL" ]; then \
      printf '%s' "<settings><mirrors><mirror><id>teamdocs-mirror</id><mirrorOf>*</mirrorOf><url>$MAVEN_MIRROR_URL</url></mirror></mirrors></settings>" > /root/.m2/settings.xml; \
    fi

COPY backend/pom.xml ./
RUN mvn -q -B -DskipTests dependency:go-offline || true

COPY backend/src ./src
COPY --from=frontend /web/dist ./src/main/resources/static
RUN mvn -q -B -DskipTests package

# ---------- 运行时镜像 ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S teamdocs && adduser -S teamdocs -G teamdocs \
    && mkdir -p /app/data/uploads /app/data/export \
    && chown -R teamdocs:teamdocs /app

COPY --from=backend /build/target/teamdocs.jar /app/teamdocs.jar

USER teamdocs
EXPOSE 8899

ENV JAVA_OPTS="-Xms256m -Xmx512m" \
    SERVER_PORT=8899 \
    STORAGE_DIR=/app/data/uploads \
    DOC_EXPORT_DIR=/app/data/export \
    TZ=Asia/Shanghai

VOLUME ["/app/data/uploads", "/app/data/export"]

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD wget -q -O - http://127.0.0.1:8899/api/health | grep -q UP || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/teamdocs.jar"]