# 배포 (GCP VM, Docker Compose)

`dev`에 `server/`·`infra/` 변경이 병합되면 GitHub Actions(`.github/workflows/deploy.yml`)가 배포해요.

1. 서버 CI(`server-ci.yml`)가 통과해야 다음으로 가요.
2. Actions에서 `./gradlew bootJar`로 `server/build/libs/app.jar`를 만들어요. VM에서는 Gradle을 돌리지 않아요.
3. `server/Dockerfile`, `app.jar`, `infra/`를 VM의 `/opt/kkulevel/`로 보내요 (호스트 키는 `VM_KNOWN_HOSTS`로 고정).
4. VM에서 `docker compose up -d --build`를 실행하고 `/actuator/health`가 UP이 될 때까지 기다려요.

```
인터넷 ──443──▶ proxy (Caddy, IP 인증서) ──edge──▶ app (Spring Boot, distroless, nonroot)
                                                     └──data(internal)──▶ postgres 18 ◀── db-backup (매일 pg_dump)
                                                                                  ▲
                                                                                  └──127.0.0.1:5432── VM (SSH 터널, DB 도구)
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
- postgres는 VM 안(`127.0.0.1:5432`)에만 열려 있어요. VPC 방화벽이 5432를 막아서 밖에서는 닿지 않고, DB 도구는 SSH 터널로 붙어요 (아래).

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

## DB 도구로 보기 (DataGrip)

평소에는 읽기 전용 계정 `kkulevel_readonly`로 봐요. 행 조회만 되고, 세션 테이블(`spring_session*`)은 읽을 수 없어요. 세션 ID가 곧 앱의 `access_token`이라서예요.

### 읽기 전용 계정 만들기 (VM에서 한 번)

```bash
sudo -iu deploy   # /opt/kkulevel은 deploy 계정 폴더라(750) 개인 계정으로는 들어갈 수 없어요
cd /opt/kkulevel/infra
docker compose exec -T postgres psql -U postgres -d kkulevel < postgres/admin/create-readonly-user.sql
docker compose exec postgres psql -U postgres -d kkulevel -c '\password kkulevel_readonly'   # 비밀번호를 물어봐요
```

- 다시 실행해도 괜찮아요. 비밀번호는 이 레포에 남기지 말고 각자 비밀번호 관리자에 둬요.
- 앞으로 마이그레이션이 만드는 테이블도 자동으로 읽을 수 있어요.
- 세션 테이블을 다시 만드는 마이그레이션 뒤나, 백업을 복원한 뒤에는 이 스크립트를 다시 실행해요. 세션 테이블을 읽지 못하게 하는 설정은 그때 있던 테이블에만 걸려서, 새로 만든 세션 테이블은 다시 읽혀요.

### DataGrip 연결

| 탭 | 항목 | 값 |
|---|---|---|
| General | Host / Port | `127.0.0.1` / `5432` |
| General | Database | `kkulevel` |
| General | User | `kkulevel_readonly` |
| SSH/SSL | Use SSH tunnel | 켬. Host는 VM 공인 IP, Port 22 |
| SSH/SSL | Username / Key | 내 PC 사용자 이름, `~/.ssh/google_compute_engine` |

- 이 VM은 OS Login을 쓰지 않아요. 내 PC에서 `gcloud compute ssh kku-level --zone us-central1-f --project kkulevel`로 한 번 접속하면 gcloud가 `~/.ssh/google_compute_engine` 키를 만들어 프로젝트 메타데이터에 등록하고, VM에 내 PC 사용자 이름과 같은 계정을 만들어요. DataGrip에는 그 이름과 키를 넣어요.
- 키를 메타데이터에 등록하려면 프로젝트에서 `roles/compute.instanceAdmin.v1`과, VM 서비스 계정(`kkulevel-vm`)에 대한 `roles/iam.serviceAccountUser`가 필요해요.

### 데이터를 고쳐야 할 때

DataGrip이 아니라 VM에서 컨테이너 안 psql로 `kkulevel_app`에 붙어요. `kkulevel_app` 비밀번호를 DataGrip에 넣으면 운영 DB 비밀번호가 각자 PC로 퍼지고, 테이블 주인 계정이라 실수로 DROP·ALTER도 돼요. 컨테이너 안에서는 소켓으로 붙어서 비밀번호가 필요 없어요.

```bash
sudo -iu deploy
cd /opt/kkulevel/infra
# 고치기 직전 덤프 (매일 백업은 최대 하루 전 것이라 되돌리기 어려워요)
(umask 077; docker compose exec -T postgres pg_dump -U postgres -Fc kkulevel > ~/before-fix-$(date +%F-%H%M).dump)
docker compose exec postgres psql -U kkulevel_app -d kkulevel
# psql에서: BEGIN; UPDATE ...; 바뀐 행 수를 확인하고 COMMIT; (틀렸으면 ROLLBACK;)
```

- 되돌릴 때는 "DB 백업"의 복원 명령에서 파일만 `~/before-fix-….dump`로 바꿔요.
- 행만 고쳐요. 테이블 구조는 마이그레이션으로만 바꿔요 (`server/docs/conventions.md` §6). 직접 바꾸면 다음 배포에서 앱의 스키마 검증이 실패해요.
