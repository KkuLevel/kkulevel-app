# 배포 이미지. jar는 GitHub Actions에서 `./gradlew bootJar`로 만들어 VM으로 보내요 (VM에서는 Gradle을 돌리지 않아요).
# 빌드 컨텍스트: server/ (build/libs/app.jar가 있어야 해요)

# 사진 폴더를 nonroot(65532) 소유로 만들어 두는 단계예요. distroless에는 셸이 없어서 여기서 만들어요.
FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70 AS prepare
RUN mkdir -p /out/data/photos

# 셸·패키지 관리자 없는 JRE 21 이미지, root가 아닌 사용자(nonroot, uid 65532)로 실행해요
FROM gcr.io/distroless/java21-debian13:nonroot@sha256:128bd878463537eef7771b50fecf68faace9089f654a2d233f1c4f344e6817d9
WORKDIR /app
# 이름 있는 볼륨을 처음 붙일 때 이 소유권이 그대로 복사돼서 앱이 사진을 쓸 수 있어요
COPY --from=prepare --chown=65532:65532 /out/data /data
COPY --chown=65532:65532 build/libs/app.jar /app/app.jar
USER 65532:65532
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
