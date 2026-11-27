# Imagem da API. A configuração (bancos, provedor de identidade, armazenamento, SMTP) é fornecida por
# variáveis de ambiente em tempo de execução: a mesma imagem serve a todos os ambientes.
# A aplicação não guarda estado em memória e pode rodar com várias réplicas.

# --- Estágio 1: compilação -------------------------------------------------------------------------
FROM gradle:9-jdk25 AS compilacao

# Proxy de saída, se a rede exigir. O Gradle não lê http_proxy: informe também GRADLE_OPTS, por exemplo
# --build-arg GRADLE_OPTS="-Dhttps.proxyHost=proxy -Dhttps.proxyPort=3128 -Dhttp.proxyHost=proxy -Dhttp.proxyPort=3128"
ARG http_proxy
ARG https_proxy
ARG no_proxy
ARG GRADLE_OPTS
ENV GRADLE_OPTS="${GRADLE_OPTS}"

WORKDIR /workspace

# Dependências primeiro, para aproveitar o cache de camadas quando só o código muda.
COPY settings.gradle build.gradle ./
RUN gradle dependencies --no-daemon -q > /dev/null

COPY src src
RUN gradle bootJar -x test --no-daemon \
 && java -Djarmode=tools -jar build/libs/arquiteturagov.jar extract --layers --launcher --destination extraido

# --- Estágio 2: execução ---------------------------------------------------------------------------
FROM eclipse-temurin:25-jre-alpine

RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app

# Camadas da menos para a mais volátil.
COPY --from=compilacao /workspace/extraido/dependencies/ ./
COPY --from=compilacao /workspace/extraido/spring-boot-loader/ ./
COPY --from=compilacao /workspace/extraido/snapshot-dependencies/ ./
COPY --from=compilacao /workspace/extraido/application/ ./

USER app
EXPOSE 8080

# Memória proporcional ao limite do contêiner; encerra em falta de memória para o orquestrador reiniciar.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

# Sondas: /actuator/health/liveness e /actuator/health/readiness
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
