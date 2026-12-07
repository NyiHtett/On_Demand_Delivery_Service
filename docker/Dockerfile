FROM node:22-alpine AS frontend-build

WORKDIR /build
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS backend-build

WORKDIR /build
COPY backend/pom.xml ./
COPY backend/src ./src
RUN mvn -DskipTests package

FROM eclipse-temurin:17-jre-jammy

RUN apt-get update \
    && apt-get install -y --no-install-recommends nginx supervisor curl mariadb-client \
    && rm -rf /var/lib/apt/lists/* \
    && rm -f /etc/nginx/sites-enabled/default

WORKDIR /app
COPY --from=backend-build /build/target/demo-0.0.1-SNAPSHOT.jar /app/app.jar
COPY --from=frontend-build /build/dist /usr/share/nginx/html
COPY backend/db/schema.sql /app/db/schema.sql
COPY backend/db/seed.sql /app/db/seed.sql
COPY docker/nginx.conf /etc/nginx/conf.d/default.conf
COPY docker/supervisord.conf /etc/supervisor/conf.d/app.conf
COPY docker/container-entrypoint.sh /usr/local/bin/container-entrypoint.sh
RUN chmod +x /usr/local/bin/container-entrypoint.sh

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD curl --fail --silent http://127.0.0.1/api/products > /dev/null || exit 1

ENTRYPOINT ["/usr/local/bin/container-entrypoint.sh"]
