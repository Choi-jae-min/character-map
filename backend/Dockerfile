# GitHub Actions에서 ./gradlew bootJar로 만든 jar를 담기만 한다.
# (jar는 CPU 종류와 상관없어서, ARM 서버용 이미지도 빠르게 만들어진다)
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY build/libs/character-map-*.jar app.jar
USER app
EXPOSE 8080
# 2GB 서버에 dev·운영·Postgres가 같이 뜨므로 메모리를 나눠 쓴다.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
