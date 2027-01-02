# syntax=docker/dockerfile:1

# 1) Frontend: confere os tipos e gera os arquivos estáticos.
FROM node:24-alpine AS web
WORKDIR /web
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) Back-end: empacota a API junto com o frontend já compilado.
#    Os testes rodam no CI (precisam de Docker), então aqui ficam de fora.
FROM maven:3.10.2-eclipse-temurin-27 AS api
WORKDIR /api
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# 3) Imagem final: só o Java e o jar, sem permissão de administrador.
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 ironlog
WORKDIR /app
COPY --from=api /api/target/*.jar app.jar
USER ironlog
EXPOSE 8080
ENV JAVA_OPTS="-XX:+UseSerialGC -XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
