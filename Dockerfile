# syntax=docker/dockerfile:1
FROM node:24-bookworm-slim AS ui
WORKDIR /src
RUN corepack enable
COPY graph-ui/package.json graph-ui/pnpm-lock.yaml graph-ui/pnpm-workspace.yaml ./
COPY graph-ui/patches ./patches
RUN pnpm install --frozen-lockfile
COPY graph-ui/ ./
RUN pnpm build

FROM maven:3.9-eclipse-temurin-25 AS server
WORKDIR /src
COPY graph-server/pom.xml graph-server/checkstyle.xml graph-server/spotbugs-exclude.xml ./
RUN mvn -q -B dependency:go-offline
COPY graph-server/src ./src
RUN mvn -q -B package -DskipTests && java -Djarmode=tools -jar target/graph-server-*.jar extract --layers --launcher --destination /layers

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --create-home --home-dir /srv/graph graph
WORKDIR /srv/graph
COPY --from=server /layers/dependencies/ ./
COPY --from=server /layers/spring-boot-loader/ ./
COPY --from=server /layers/snapshot-dependencies/ ./
COPY --from=server /layers/application/ ./
COPY --from=ui /src/build ./ui
# Giao diện sửa từ Hubble của Apache HugeGraph, đưa đi đâu cũng phải kèm giấy phép và lời ghi nguồn của họ.
COPY NOTICE ./
COPY graph-ui/LICENSE graph-ui/NOTICE ./graph-ui/
RUN mkdir data && chown graph data
USER graph
VOLUME /srv/graph/data
EXPOSE 8080
ENV GRAPH_ADDRESS=0.0.0.0 GRAPH_UI_DIRECTORY=./ui
# RocksDB dùng bộ nhớ ngoài heap để đệm khi đọc, nên heap chỉ lấy một nửa.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:+ExitOnOutOfMemoryError", "--enable-native-access=ALL-UNNAMED", "org.springframework.boot.loader.launch.JarLauncher"]
