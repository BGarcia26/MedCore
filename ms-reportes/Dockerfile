# =============================================================
#  MedCore - ms-reportes
#  Build multi-etapa: compila con Maven y ejecuta solo con JRE.
# =============================================================

# ---------- Etapa 1: compilación ----------
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /build

# Copiamos primero el pom para cachear la descarga de dependencias:
# si solo cambia el código fuente, esta capa se reutiliza.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Etapa 2: ejecución ----------
# JRE (no JDK) sobre Alpine: imagen liviana y con menor superficie de ataque.
FROM eclipse-temurin:21-jre-alpine
# Fuentes requeridas por JasperReports para generar PDFs.
RUN apk add --no-cache fontconfig ttf-dejavu
# Usuario sin privilegios: el contenedor no corre como root.
RUN addgroup -S medcore && adduser -S medcore -G medcore
WORKDIR /app
COPY --from=build --chown=medcore:medcore /build/target/*.jar app.jar
USER medcore

ENV PORT=8089 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.awt.headless=true"
EXPOSE 8089

# Docker/Swarm marcan el contenedor como "unhealthy" y lo reemplazan si deja de responder.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT}/actuator/health" | grep -q '"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
