# 배포 (GCP VM, Docker Compose)

`dev`에 `server/`·`infra/` 변경이 병합되면 GitHub Actions(`.github/workflows/deploy.yml`)가 배포해요.

1. 서버 CI(`server-ci.yml`)가 통과해야 다음으로 가요.
2. Actions에서 `./gradlew bootJar`로 `server/build/libs/app.jar`를 만들어요. VM에서는 Gradle을 돌리지 않아요.
3. `server/Dockerfile`, `app.jar`, `infra/`를 VM의 `/opt/kkulevel/`로 보내요 (호스트 키는 `VM_KNOWN_HOSTS`로 고정).
4. VM에서 `docker compose up -d --build`를 실행하고 `/actuator/health`가 UP이 될 때까지 기다려요.

```
인터넷 ──443──▶ proxy (Caddy, IP 인증서) ──edge──▶ app (Spring Boot, distroless, nonroot)
                                                     └──data(internal)──▶ postgres 18 ◀── db-backup (매일 pg_dump)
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

# 3) DB 백업 폴더 (sudo가 되는 계정으로). 백업 컨테이너의 postgres 사용자(uid 70)만 쓰고 읽어요
sudo install -d -o 70 -g 70 -m 700 /opt/kkulevel/backups
```

- FCM 키가 아직 없으면 `touch fcm-service-account.json`으로 빈 파일을 두고(Compose가 파일을 요구해요), `infra/.env`에 `FCM_CREDENTIALS_PATH=/run/secrets/fcm-disabled`를 넣어요. 앱은 키 파일을 못 찾으면 푸시를 로그로만 남겨요. 키를 받으면 파일을 바꾸고 그 줄을 지운 뒤 `docker compose up -d`를 다시 해요.
- `db_app_password`는 postgres 볼륨이 처음 만들어질 때만 쓰여요. 나중에 바꾸려면 DB에서 `ALTER ROLE`도 같이 해요.

## 운영

```bash
cd /opt/kkulevel/infra
docker compose ps
docker compose logs -f app
```

- TLS: Caddy가 공인 IP로 Let's Encrypt 인증서(shortlived, 약 6일)를 받고 갱신해요. 처음 발급이 안 되면 `docker compose logs proxy`를 봐요. 80·443이 VPC 방화벽에서 열려 있어야 해요 (이미 열려 있음).
- 밖으로 열린 포트는 80(→ 443), 443뿐이에요. `/actuator/*`(health 빼고)와 Swagger는 Caddy에서 막고, prod 프로필에서도 꺼요.

## DB 백업

`db-backup` 컨테이너가 매일 `pg_dump`로 DB를 백업해요 (`postgres/backup.sh`).

- **위치:** VM의 `/opt/kkulevel/backups/kkulevel-YYYY-MM-DD.dump` (pg_dump custom 형식). 7일치를 남기고 더 오래된 것은 지워요.
- **시각:** 컨테이너가 뜰 때 오늘 백업이 없으면 바로 하나 만들고, 그 뒤로는 매일 새벽 4시(한국 시간)가 지나면 하나 만들어요.
- **남는 범위:** 볼륨이 아니라 VM 폴더라서 `docker compose down -v`를 해도 남아요. VM 디스크가 망가지면 같이 사라지니, 데모 전처럼 중요한 때는 내 PC로 받아 둬요.
- 백업 폴더를 만들기 전에 배포됐으면 컨테이너가 쓰지 못한다고 로그를 남겨요. 위 "처음 한 번"의 3)을 한 뒤 `docker compose restart db-backup`을 해요.

```bash
cd /opt/kkulevel/infra
docker compose ps db-backup        # 25시간 안에 만든 백업이 없으면 unhealthy
docker compose logs db-backup      # "saved /backups/kkulevel-2026-12-07.dump (…)"
sudo ls -lh /opt/kkulevel/backups

# 내 PC로 받기: VM에서 내 홈으로 복사한 뒤
sudo install -m 600 -o "$USER" /opt/kkulevel/backups/kkulevel-2026-12-07.dump ~/
# 내 PC에서: gcloud compute scp <VM 이름>:~/kkulevel-2026-12-07.dump .
```

**복원** (백업 시점으로 되돌려요. 그 뒤에 바뀐 데이터는 사라져요):

```bash
cd /opt/kkulevel/infra
docker compose stop app            # 복원하는 동안 앱이 DB를 쓰지 않게 해요
sudo cat /opt/kkulevel/backups/kkulevel-2026-12-07.dump \
  | docker compose exec -T postgres pg_restore -U postgres -d kkulevel --clean --if-exists
docker compose start app
```

- 테이블을 지우고 백업 내용으로 다시 만들어요. 테이블 주인(`kkulevel_app`)과 Flyway 기록(`flyway_schema_history`)도 백업대로 돌아와요.
- 복원한 백업보다 새 마이그레이션이 있으면, 앱이 시작할 때 Flyway가 다시 적용해요.
