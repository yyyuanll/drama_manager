FROM eclipse-temurin:17-jdk-alpine AS builder
WORKDIR /build
COPY pom.xml .
COPY mvnw .
COPY .mvn .mvn
RUN ./mvnw dependency:go-offline -B
COPY src ./src
RUN ./mvnw clean package -DskipTests -B

FROM eclipse-temurin:17-jre-alpine
LABEL maintainer="dm-store@example.com"
LABEL description="剧本杀门店管理平台后端服务"
RUN apk add --no-cache tzdata curl
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone
RUN addgroup -g 1000 dmstore && \
    adduser -u 1000 -G dmstore -s /bin/sh -D dmstore
WORKDIR /app
COPY --from=builder /build/target/dm-store-admin-*.jar app.jar
RUN mkdir -p logs && chown -R dmstore:dmstore /app
USER dmstore
EXPOSE 8080
ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -XX:+UseContainerSupport"
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8080/api/health || exit 1
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
