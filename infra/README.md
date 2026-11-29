# 배포 (GCP VM, Docker Compose)

`dev`에 `server/`·`infra/` 변경이 병합되면 GitHub Actions(`.github/workflows/deploy.yml`)가 배포해요.

1. 서버 CI(`server-ci.yml`)가 통과해야 다음으로 가요.
2. Actions에서 `./gradlew bootJar`로 `server/build/libs/app.jar`를 만들어요. VM에서는 Gradle을 돌리지 않아요.
3. `server/Dockerfile`, `app.jar`, `infra/`를 VM의 `/opt/kkulevel/`로 보내요 (호스트 키는 `VM_KNOWN_HOSTS`로 고정).
4. VM에서 `docker compose up -d --build`를 실행하고 `/actuator/health`가 UP이 될 때까지 기다려요.

```
인터넷 ──443──▶ proxy (Caddy, IP 인증서) ──edge──▶ app (Spring Boot, distroless, nonroot)
                                                     └──data(internal)──▶ postgres 18
```

## 처음 한 번 VM에서 할 일 (`deploy` 계정)

```bash
cd /opt/kkulevel
# 1) 공개 설정값
mkdir -p infra && cp infra/env.example infra/.env   # 첫 배포 뒤에 파일이 생겨요. 없으면 직접 만들어요
vi infra/.env                                       # PUBLIC_IP, KAKAO_CLIENT_IDS, GOOGLE_CLIENT_IDS

# 2) 비밀값 파일 (폴더는 700, 파일은 컨테이너의 다른 uid가 읽어야 해서 644)
cd /opt/kkulevel/secrets
openssl rand -base64 32 | tr -d '\n' > postgres_password     # DB 관리자
openssl rand -base64 32 | tr -d '\n' > db_app_password       # 앱 전용 DB 계정 (kkulevel_app)
# Firebase 콘솔 > 프로젝트 설정 > 서비스 계정 > 새 비공개 키 → fcm-service-account.json 으로 저장
chmod 644 postgres_password db_app_password fcm-service-account.json
```

- FCM 키가 아직 없으면 `touch fcm-service-account.json`으로 빈 파일을 두고(Compose가 파일을 요구해요), `infra/.env`에 `FCM_CREDENTIALS_PATH=/run/secrets/fcm-disabled`를 넣어요. 앱은 키 파일을 못 찾으면 푸시를 로그로만 남겨요. 키를 받으면 파일을 바꾸고 그 줄을 지운 뒤 `docker compose up -d`를 다시 해요.
- `db_app_password`는 postgres 볼륨이 처음 만들어질 때만 쓰여요. 나중에 바꾸려면 DB에서 `ALTER ROLE`도 같이 해요.

## 운영

```bash
cd /opt/kkulevel/infra
docker compose ps
docker compose logs -f app
docker compose exec postgres pg_dump -U postgres kkulevel > ~/backup-$(date +%F).sql   # 데모 전에 한 번
```

- TLS: Caddy가 공인 IP로 Let's Encrypt 인증서(shortlived, 약 6일)를 받고 갱신해요. 처음 발급이 안 되면 `docker compose logs proxy`를 봐요. 80·443이 VPC 방화벽에서 열려 있어야 해요 (이미 열려 있음).
- 밖으로 열린 포트는 80(→ 443), 443뿐이에요. `/actuator/*`(health 빼고)와 Swagger는 Caddy에서 막고, prod 프로필에서도 꺼요.
