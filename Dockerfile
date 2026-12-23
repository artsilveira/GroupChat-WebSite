# 1. Site
FROM node:26-alpine AS site
WORKDIR /site
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. API, com o site dentro
FROM maven:3.9-eclipse-temurin-25 AS api
WORKDIR /api
COPY backend/pom.xml ./
RUN mvn -q dependency:go-offline
COPY backend/src/main src/main
COPY --from=site /site/dist src/main/resources/static
RUN mvn -q package && java -Djarmode=tools -jar target/papagaio.jar extract --destination /app

# 3. Cache de inicialização: a aplicação inicia sem banco, grava o que carregou e encerra.
#    As opções do Java precisam ser as mesmas da execução, senão o cache é ignorado.
FROM eclipse-temurin:25-jre AS cache
WORKDIR /app
COPY --from=api /app ./
RUN SPRING_DATASOURCE_URL=jdbc:postgresql://localhost/sem-banco \
    java -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xmx160m -Xss512k -XX:AOTCacheOutput=app.aot \
    -Dspring.main.lazy-initialization=true -Dspring.flyway.enabled=false -Dspring.context.exit=onRefresh \
    -jar papagaio.jar

# 4. Execução
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=cache /app ./
ENV JAVA_OPTS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xmx160m -Xss512k -XX:AOTCache=app.aot -Dspring.main.lazy-initialization=true"
USER 1000
CMD ["sh", "-c", "exec java $JAVA_OPTS -jar papagaio.jar"]
