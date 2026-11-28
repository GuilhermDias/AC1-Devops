# Etapa 1: build. Os testes rodam no CI (mvn verify), fora da imagem.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /gateway

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# Etapa 2: imagem final (apenas JRE + jar)
FROM eclipse-temurin:21-jre
WORKDIR /gateway

COPY --from=build /gateway/target/*.jar gateway.jar

RUN useradd --system gateway
USER gateway

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/gateway/gateway.jar"]
