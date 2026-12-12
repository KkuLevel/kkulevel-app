# 배포 (GCP VM, Docker Compose)

배포는 GitHub Actions의 Deploy(`.github/workflows/deploy.yml`)를 손으로 실행할 때만 해요. `dev`에 병합돼도 자동으로 배포하지 않아요. 이미지는 Actions에서 한 번만 빌드하고, VM은 스캔한 그 이미지를 digest로 받아서 실행해요.

```bash
# Actions 화면에서 Deploy → Run workflow → 브랜치 dev를 골라도 같아요. digest는 비워 둬요
gh workflow run deploy.yml --ref dev
```

- `dev`가 아닌 브랜치로 실행하면 배포 job이 돌지 않아요.
- 실행한 시점의 `dev` 최신 커밋을 배포해요. 서버나 `infra/` 변경을 병합한 뒤 VM에 반영하려면 병합한 사람이 실행해요.

1. 서버 CI(`server-ci.yml`)와 보안 검사(`security.yml`)가 통과해야 다음으로 가요.
2. `image.yml`이 `./gradlew bootJar`와 `server/Dockerfile`로 이미지를 빌드해 Artifact Registry(`us-central1-docker.pkg.dev/kkulevel/kkulevel/app`)에 올리고, 올린 digest를 Trivy로 스캔해요. High·Critical이 나오면 배포하지 않아요.
3. `infra/`와 배포 스크립트(`deploy-vm.sh`)를 VM의 `/opt/kkulevel/`로 보내요. IAP 터널과 OS Login으로 접속하고 `deploy` 계정으로 실행해요 (호스트 키는 `deploy.yml`에 고정). Dockerfile과 jar는 보내지 않아요.
4. VM이 그 digest를 받아요(`docker pull 이미지@sha256:...`). 배포가 `infra/.env`의 `APP_IMAGE` 줄을 그 참조로 바꾸고 `docker compose up -d`를 실행해요.
5. `/actuator/health`가 UP이 될 때까지 기다린 뒤, 올린 digest와 VM에서 도는 `app` 컨테이너의 이미지 digest를 비교해요. 다르면 배포가 실패해요.
6. 성공하면 `infra/app-image.history`에 한 줄을 남기고, Artifact Registry의 `deployed` 태그를 그 digest로 옮겨요. `image-scan.yml`이 매일 이 태그의 이미지를 스캔해요.

- **GCP 인증:** Actions는 서비스 계정 키 없이 Workload Identity Federation으로 `github-deploy` 서비스 계정을 써요 (`gcp/20-wif.sh`). 제공자 이름과 서비스 계정은 저장소 변수 `GCP_WORKLOAD_IDENTITY_PROVIDER`, `GCP_SERVICE_ACCOUNT`에 있어요.
- **VM이 이미지를 받는 방법:** VM의 서비스 계정은 Artifact Registry를 읽을 수 없어요. 배포 job이 받은 30분짜리 액세스 토큰을 SSH 표준 입력으로 넘기고, VM은 임시 폴더(`DOCKER_CONFIG`)에 로그인해 이미지를 받은 뒤 로그아웃하고 그 폴더를 지워요. 그래서 VM에서 사람이 `docker compose pull`을 하면 `app`은 인증 오류가 나요. 이미지를 바꾸려면 아래 "이전 이미지로 되돌리기"처럼 배포를 실행해요.
- **`APP_IMAGE`:** `infra/.env`의 `APP_IMAGE=이미지@sha256:...` 줄은 배포가 써요. 손으로 고치지 않아요(급하게 되돌릴 때만 예외). 이 줄이 있어야 `docker compose ps`·`logs`·`exec`가 돼요. 다른 줄은 배포가 건드리지 않아요.
- VM에 남는 `app` 이미지는 지금 것(`kkulevel-app:current`)과 바로 앞에 성공한 것(`kkulevel-app:previous`) 둘이에요. 더 오래된 것은 배포가 끝날 때 지워요.

## 이전 이미지로 되돌리기

되돌릴 수 있는 것은 전에 배포에 성공한 이미지뿐이에요. Artifact Registry에는 스캔이나 health 확인에서 떨어진 이미지도 커밋 SHA 태그를 단 채 남아 있어서, 거기서 고르지 않아요.

**1) 되돌릴 digest 찾기**

VM의 `/opt/kkulevel/infra/app-image.history`에서 골라요. 스캔을 통과하고 배포에 성공한 이미지마다 `시각(UTC) 이미지@sha256:...` 한 줄이 있고, 마지막 줄이 가장 최근에 성공한 배포예요.

```bash
sudo -iu deploy
tail -n 5 /opt/kkulevel/infra/app-image.history
```

**2) 그 digest로 배포하기**

Actions > Deploy > Run workflow에서 브랜치는 `dev`, `digest`에 `sha256:...`를 넣어요. 검사와 빌드를 건너뛰고 VM이 그 이미지를 받아 `docker compose up -d`를 해요. health 확인과 digest 비교는 평소 배포와 같아요.

```bash
gh workflow run deploy.yml --ref dev -f digest=sha256:<64자>
```

- `app-image.history`에 없는 digest를 넣으면 VM의 파일을 바꾸기 전에 실패해요. `dev`가 아닌 브랜치에서 실행하면 배포 job이 돌지 않아요.
- Artifact Registry는 30일이 지난 이미지를 지우고, 최근 10개와 `deployed` 태그가 가리키는 이미지만 날짜와 상관없이 남겨요 (`gcp/10-artifact-registry.sh`). 기록에 있어도 이미 지워진 이미지는 받지 못해요.

Actions를 쓸 수 없으면 VM에 남아 있는 바로 앞 이미지로 직접 되돌려요. 배포는 지금 이미지에 `kkulevel-app:current`, 바로 앞에 성공한 이미지에 `kkulevel-app:previous` 태그를 붙여 두고, 이 둘만 VM에 남겨요.

```bash
sudo -iu deploy
cd /opt/kkulevel/infra
# 바로 앞 이미지의 참조(us-central1-docker.pkg.dev/...@sha256:...)
docker image inspect --format '{{range .RepoDigests}}{{println .}}{{end}}' kkulevel-app:previous | grep '^us-central1-docker.pkg.dev/'
vi .env                            # APP_IMAGE= 줄을 위에서 나온 참조로 바꿔요
docker compose up -d app
```

- 이렇게 직접 되돌리면 `app-image.history`와 Artifact Registry의 `deployed` 태그는 바뀌지 않아요. 매일 이미지 스캔은 되돌리기 전 이미지를 계속 스캔하니, Actions를 쓸 수 있게 되면 같은 digest로 2)를 실행해 맞춰요.
- `infra/`의 Compose 설정과 DB는 되돌리지 않아요. 이미지만 바꿔요. 그 사이에 마이그레이션이 DB 스키마를 바꿨다면 이전 이미지가 스키마 검증에서 실패해 시작하지 못할 수 있으니 `docker compose logs app`을 확인해요.
- 다음에 Deploy를 digest 없이 실행하면 다시 `dev`의 최신 커밋이 배포돼요. 그 전에 문제가 된 커밋을 `dev`에서 revert해요.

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
grep '^APP_IMAGE=' .env            # 지금 배포된 이미지 (이미지@sha256:...)
```

- TLS: Caddy가 공인 IP로 Let's Encrypt 인증서(shortlived, 약 6일)를 받고 갱신해요. 처음 발급이 안 되면 `docker compose logs proxy`를 봐요. 80·443이 VPC 방화벽에서 열려 있어야 해요 (이미 열려 있음).
- 밖으로 열린 포트는 80(→ 443), 443뿐이에요. `/actuator/*`(health 빼고)와 Swagger는 Caddy에서 막고, prod 프로필에서도 꺼요.
- postgres는 VM 안(`127.0.0.1:5432`)에만 열려 있어요. VPC 방화벽이 5432를 막아서 밖에서는 닿지 않고, DB 도구는 SSH 터널로 붙어요 (아래).

## DB 백업

`db-backup` 컨테이너가 매일 `pg_dump`로 DB를 백업해요 (`postgres/backup.sh`).

- **위치:** VM의 `/opt/kkulevel/backups/kkulevel-YYYY-MM-DD.dump` (pg_dump custom 형식). 7일치를 남기고 더 오래된 것은 지워요.
- **시각:** 컨테이너가 뜰 때 오늘 백업이 없으면 바로 하나 만들고, 그 뒤로는 매일 새벽 4시(한국 시간)가 지나면 하나 만들어요.
- **남는 범위:** 볼륨이 아니라 VM 폴더라서 `docker compose down -v`를 해도 남아요. VM 디스크가 망가지면 같이 사라지지만, 같은 파일을 버킷에도 올려 둬요 (아래 "버킷에 보관").
- 백업 폴더를 만들기 전에 배포됐으면 컨테이너가 쓰지 못한다고 로그를 남겨요. 위 "처음 한 번"의 3)을 한 뒤 `docker compose restart db-backup`을 해요.

```bash
cd /opt/kkulevel/infra
docker compose ps db-backup        # 25시간 안에 만든 백업이 없으면 unhealthy
docker compose logs db-backup      # "saved /backups/kkulevel-2026-12-07.dump (…)"
sudo ls -lh /opt/kkulevel/backups

# 내 PC로 받기: VM에서 내 홈으로 복사한 뒤
sudo install -m 600 -o "$USER" /opt/kkulevel/backups/kkulevel-2026-12-07.dump ~/
# 내 PC에서: gcloud compute scp kku-level:~/kkulevel-2026-12-07.dump . --zone us-central1-f --project kkulevel --tunnel-through-iap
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
- 앱이 뜰 때 탈퇴한 사용자의 사진 폴더를 지워요. `users`에 행이 있고 탈퇴한 사용자의 폴더만 지우고 탈퇴는 되돌릴 수 없어서, 복원 전에 끌 필요는 없어요. 끄려면 `.env`에 `PHOTO_CLEANUP_ENABLED=false`를 넣고 `docker compose up -d app`으로 다시 띄워요.

### 버킷에 보관

`.github/workflows/backup-upload.yml`이 매일 한국 시간 5시 30분에 그날 dump를 `gs://kkulevel-db-backups/kkulevel-YYYY-MM-DD.dump`로 올려요. VM에 접속하지 못해도 여기서 받을 수 있어요.

- **올리는 방법:** deploy.yml처럼 IAP·OS Login으로 VM에 들어가 `sudo cat`으로 읽은 바이트를 러너 디스크에 쓰지 않고 바로 올려요. `github-deploy`는 이 버킷에 새 객체를 만들 수만 있어서 같은 이름을 덮어쓰지 못해요. 같은 날 두 번째 실행은 "이미 있어요"로 끝나요.
- **실패하는 때:** VM에 그날 파일이 없거나 비어 있으면 실패해요. 어제 파일을 대신 올리지 않아요. 새벽 4시 전에 손으로 돌릴 때는 Actions의 "Backup upload"에서 날짜를 넣어요.
- **보관 기간:** 버킷이 30일이 지난 객체를 지워요. VM 폴더는 7일치예요.
- **버킷을 처음 만들 때:** `infra/gcp/40-backup-bucket.sh`를 한 번 실행해요.

**받기.** 객체를 읽으려면 그 버킷의 `roles/storage.objectViewer`(목록과 읽기)가 필요해요. `github-deploy`에는 읽기 권한이 없어서, 받는 사람 계정에 따로 줘요.

```bash
gcloud storage ls gs://kkulevel-db-backups/ --project kkulevel
gcloud storage cp gs://kkulevel-db-backups/kkulevel-2026-12-07.dump . --project kkulevel
pg_restore --list kkulevel-2026-12-07.dump | head   # 목차가 나오면 읽을 수 있는 파일이에요
```

**버킷에서 받은 파일로 복원.** 위 "복원"과 같고 파일만 다르게 가져와요. 22번은 IAP로만 열려 있어서 `--tunnel-through-iap`로 옮겨요.

```bash
# 내 PC에서: VM의 내 홈으로 옮겨요
gcloud compute scp kkulevel-2026-12-07.dump kku-level:~/ --zone us-central1-f --project kkulevel --tunnel-through-iap

# VM에서: OS Login 계정은 deploy가 아니라서 compose 명령은 deploy로 돌려요.
# 파일은 내 계정이 읽어 표준 입력으로 넘겨요 (deploy는 내 홈을 읽지 못해요)
DOCKER='sudo -u deploy -H bash -c'
$DOCKER 'cd /opt/kkulevel/infra && docker compose exec -T postgres pg_restore --list' < ~/kkulevel-2026-12-07.dump | head   # 목차 확인
$DOCKER 'cd /opt/kkulevel/infra && docker compose stop app'
$DOCKER 'cd /opt/kkulevel/infra && docker compose exec -T postgres pg_restore -U postgres -d kkulevel --clean --if-exists' < ~/kkulevel-2026-12-07.dump
$DOCKER 'cd /opt/kkulevel/infra && docker compose start app'
rm ~/kkulevel-2026-12-07.dump
```

- 복원 전에 목차가 나오는지 먼저 봐요. 목차가 나오지 않으면 파일이 깨진 것이니 `stop app`을 하지 않아요.
- 복원 뒤 확인과 주의는 위 "복원"과 같아요.

## DB 도구로 보기 (DataGrip)

평소에는 읽기 전용 계정 `kkulevel_readonly`로 봐요. 행 조회만 되고, 세션 테이블(`spring_session*`)은 읽을 수 없어요. 세션 ID가 곧 앱의 `access_token`이라서예요.

### VM 접속 (IAP 터널, OS Login)

VM은 OS Login을 써요. 프로젝트나 VM 메타데이터에 SSH 키를 등록하지 않고, 내 Google 계정의 IAM 역할로 들어가요. 22번 포트는 IAP 대역(`35.235.240.0/20`)에만 열려 있어서 IAP 터널로만 붙어요.

필요한 역할은 관리자가 `infra/gcp/30-iap-oslogin-firewall.sh grant user:<내 Google 계정>`으로 줘요.

| 역할 | 범위 | 쓰는 곳 |
|---|---|---|
| `roles/compute.osAdminLogin` | VM `kku-level` | OS Login으로 들어가고 `sudo`를 써요 |
| `roles/iap.tunnelResourceAccessor` | 프로젝트 | IAP 터널을 열어요 |
| `sshProjectViewer` (커스텀 역할) | 프로젝트 | `gcloud compute ssh`가 프로젝트 메타데이터를 읽어요 |
| `roles/iam.serviceAccountUser` | 서비스 계정 `kkulevel-vm` | 서비스 계정이 붙은 VM에 OS Login으로 들어가요 |

이 VM은 게스트 속성이 꺼져 있어서, gcloud가 처음 접속할 때 호스트 키를 확인하지 않고 받아요. 처음 접속하기 전에 배포가 고정해 둔 키(`deploy.yml`의 `VM_HOST_KEY`)를 gcloud의 known_hosts에 넣어 두면 gcloud가 그 키로 확인해요. 레포 루트에서 실행해요.

```bash
install -m 700 -d ~/.ssh
printf 'compute.1672730327042121601 %s\n' "$(grep -o 'ssh-ed25519 [^ ]*' .github/workflows/deploy.yml)" >> ~/.ssh/google_compute_known_hosts
```

이미 접속한 적이 있으면 `ssh-keygen -lF compute.1672730327042121601 -f ~/.ssh/google_compute_known_hosts`로 본 지문이 `grep -o 'ssh-ed25519 [^ ]*' .github/workflows/deploy.yml | ssh-keygen -lf -`와 같은지 봐요. 다르면 그 줄을 지우고 위 명령을 실행해요.

```bash
gcloud compute ssh kku-level --zone us-central1-f --project kkulevel --tunnel-through-iap
```

- 처음 실행하면 gcloud가 `~/.ssh/google_compute_engine` 키를 만들어 내 OS Login 프로필에 올려요.
- VM에는 OS Login 사용자(Google 계정에서 만든 이름, 예: `hong_gmail_com`)로 들어가요. `/opt/kkulevel`은 `deploy` 계정 폴더라(750) 작업할 때는 `sudo -iu deploy`로 바꿔요.
- `--zone`과 `--project`를 빼면 gcloud가 존과 프로젝트를 찾으려고 위 역할에 없는 권한을 더 요구해요.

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

DataGrip은 IAP 터널을 직접 열지 못해요. 내 PC의 2222번 포트에서 VM의 22번 포트로 가는 터널을 먼저 띄우고, DataGrip을 쓰는 동안 그 터미널을 켜 둬요.

```bash
gcloud compute start-iap-tunnel kku-level 22 --local-host-port=localhost:2222 --zone us-central1-f --project kkulevel
```

DataGrip의 SSH 사용자 이름은 내 OS Login 사용자 이름이에요. VM에 접속해서 봐요.

```bash
gcloud compute ssh kku-level --zone us-central1-f --project kkulevel --tunnel-through-iap --command whoami
```

| 탭 | 항목 | 값 |
|---|---|---|
| General | Host / Port | `127.0.0.1` / `5432` |
| General | Database | `kkulevel` |
| General | User | `kkulevel_readonly` |
| SSH/SSL | Use SSH tunnel | 켬. Host `localhost`, Port `2222` |
| SSH/SSL | Username / Key | 위에서 본 OS Login 사용자 이름, `~/.ssh/google_compute_engine` |

- 키는 위 "VM 접속"의 `gcloud compute ssh`를 한 번 실행하면 생기고 OS Login 프로필에 올라가요.
- 처음 붙을 때 DataGrip이 호스트 키를 받을지 물어요. 지문이 배포가 고정해 둔 키(`.github/workflows/deploy.yml`의 `VM_HOST_KEY`)와 같을 때만 받아요. 그 키의 지문은 `grep -o 'ssh-ed25519 [^ ]*' .github/workflows/deploy.yml | ssh-keygen -lf -`로 봐요.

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
