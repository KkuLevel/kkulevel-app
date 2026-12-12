# DB (PostgreSQL) 설정

**테이블은 직접 만들지 않아요.** 앱이 시작할 때 Flyway가 `src/main/resources/db/migration/`의 마이그레이션을 번호 순서대로 적용해요.
빈 DB에 처음 띄우면 아래 테이블이 모두 생기고, 이미 적용된 마이그레이션은 건너뛰어요 (`flyway_schema_history`에 기록돼요).
사람이 할 일은 **PostgreSQL을 띄우고 접속 정보(환경 변수)를 넣는 것**뿐이에요.

**PostgreSQL은 어디서나 Docker로 같은 이미지(`postgres:18-alpine`)를 띄워요.** 각자 PC에 따로 설치하지 않아요.

| 어디서 | 파일 | 띄우는 방법 |
|---|---|---|
| 내 PC | [`server/compose.local.yml`](../compose.local.yml) | 아래 "내 PC" |
| 테스트 | `src/test/kotlin/.../TestcontainersConfiguration.kt` | `./gradlew check`가 알아서 띄워요 |
| VM | [`infra/docker-compose.yml`](../../infra/docker-compose.yml)의 `postgres` | Actions에서 배포 워크플로를 실행하면 띄워요 |

- 테이블을 SQL로 직접 만들거나 고치지 않아요. 스키마는 마이그레이션으로만 바꿔요 (서버 컨벤션 §6). 직접 고치면 다른 사람 DB, 테스트, VM과 달라져요.
- DB 이미지나 버전을 바꾸려면 세 파일을 같이 바꾸는 PR을 올려요. VM은 digest까지 고정해서 Dependabot이 올려 줘요.

## 테이블과 마이그레이션

| 마이그레이션 | 테이블 | 소유 기능 | 담당 |
|---|---|---|---|
| V1 | (기준선, 테이블 없음) | — | 이종원 |
| V2 | `level_photos` | photo | 손의권 |
| V3 | `device_tokens` | notify | 손의권 |
| V4 | `user_scales` | scale | 이종원 |
| V5, V9 | `reference_outfits`, `level_labels` (시드 15장, 구간 문구) | onboarding | 이종원 |
| V6 | `notifications` | notify | 손의권 |
| V7 | `appointments`, `appointment_participants` | appointment | 최서준 |
| V10 | `spring_session`, `spring_session_attributes` (로그인 세션) | auth | 김준엽 |
| V11 | `appointment_feedbacks` | feedback | 손의권 |
| V12 | `users` | auth | 김준엽 |
| V13 | `onboarding_ratings` | onboarding | 김준엽 |
| V14 | (사용자 id 컬럼 8개에 `users` 외래키, #124) | 공통 | 이종원 |
| V15 | `friendships` (#273) | friend | 이종원 |
| V16 | `notification_settings` (푸시 종류별 수신 설정, #274) | notify | 손의권 |
| V17 | (이미 탈퇴한 사용자의 `friendships`·`device_tokens`·`notification_settings`·`level_photos` 행 삭제, #296) | 공통 | 이종원 |
| V18 | (`notifications.appointment_id` nullable, `friend_request` 종류, `notifications.actor_user_id`, `notification_settings.friend_request`, #297) | notify | 이종원 |

- 번호는 병합 순서와 같게 올라가야 해요. 더 큰 번호가 이미 적용된 DB에는 Flyway가 작은 번호를 나중에 적용하지 않고 검증 오류를 내요. PR을 올리기 전에 `dev`와 열린 PR의 번호를 확인해요.
- 새 테이블은 **다음 빈 번호**로 마이그레이션을 추가해요. 이미 병합된 파일은 고치지 않아요 (서버 컨벤션 §6).
- 사용자 id 컬럼에는 `users` 외래키가 있어요 (V14). 새 테이블에 사용자 id 컬럼을 만들면 같은 마이그레이션에서 `REFERENCES users (id)`를 걸어요.

## 내 PC (local 프로필)

```sh
cd server
cp .env.example .env                        # 처음 한 번. DB_USERNAME, DB_PASSWORD 등을 채워요
docker compose -f compose.local.yml up -d   # PostgreSQL (127.0.0.1:5432, 볼륨 postgres-data)
./gradlew bootRun                           # 시작하면서 마이그레이션이 적용돼요
```

- `.env`의 `DB_URL`은 `jdbc:postgresql://localhost:5432/kkulevel`이에요 (`compose.local.yml`의 `POSTGRES_DB`).
- 소셜 로그인을 써 보려면 `KAKAO_CLIENT_IDS`, `GOOGLE_CLIENT_IDS`를 채워요. 비어 있으면 그 로그인만 503이고 앱은 떠요. 이메일 가입·로그인은 설정 없이 돼요.
- 5432 포트를 이미 쓰고 있다는 오류가 나면, PC에 따로 설치한 PostgreSQL을 끄거나 그 서비스를 멈춰요.

자주 쓰는 명령 (`server/`에서):

| 하려는 것 | 명령 |
|---|---|
| 상태 보기 | `docker compose -f compose.local.yml ps` |
| 테이블 보기 | `docker compose -f compose.local.yml exec postgres sh -c 'psql -U "$POSTGRES_USER" -d kkulevel -c "\\dt"'` |
| SQL 직접 보기 (psql) | `docker compose -f compose.local.yml exec postgres sh -c 'psql -U "$POSTGRES_USER" -d kkulevel'` |
| 적용된 마이그레이션 | psql에서 `SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;` |
| 멈추기 (데이터는 남아요) | `docker compose -f compose.local.yml down` |
| 처음부터 다시 (데이터도 지워요) | `docker compose -f compose.local.yml down -v` 뒤 `up -d`, 그리고 `./gradlew bootRun` |

- 다른 사람의 마이그레이션이 병합된 `dev`를 받은 뒤에는 `./gradlew bootRun`만 다시 하면 새 마이그레이션이 적용돼요.
- 내 브랜치에서 만든 마이그레이션을 고쳤거나 번호를 바꿨으면 Flyway가 체크섬 오류를 내요. 이때는 위의 "처음부터 다시"를 해요. 병합된 마이그레이션은 고치지 않아요.

## 테스트

`./gradlew check`가 Testcontainers로 같은 이미지의 PostgreSQL 컨테이너를 띄우고 같은 마이그레이션을 적용해요. Docker만 켜져 있으면 돼요.
- 테스트 DB에만 있는 Flyway 콜백(`src/test/resources/db/test-callbacks/afterMigrate.sql`)이 사용자 1~100을 만들어 둬요. 외래키가 있어도 `TestTokens.bearer(1)`처럼 바로 쓸 수 있어요. 테스트에서 새로 가입한 사용자는 101번부터예요.
- `FullFlowTest`가 가입 → 착장 조회 → 평가 → 내 정보(`onboarded`) → 로그아웃을 실제 DB로 한 번에 확인해요.

## VM (prod 프로필)

[`infra/docker-compose.yml`](../../infra/docker-compose.yml)의 `postgres` 서비스예요 (#118). 처음 설정과 운영 명령은 [`infra/README.md`](../../infra/README.md)를 봐요.

- 이미지는 내 PC·테스트와 같은 `postgres:18-alpine`이고, digest까지 고정해요.
- `data` 네트워크(`internal: true`)에만 붙고 포트를 밖으로 열지 않아요. 앱만 붙어요.
- 앱은 superuser가 아닌 `kkulevel_app` 계정으로 붙어요. 빈 볼륨으로 처음 뜰 때 [`infra/postgres/init/01-create-app-user.sql`](../../infra/postgres/init/01-create-app-user.sql)이 이 계정과 `kkulevel` DB를 만들어요. 테이블은 앱이 시작할 때 이 계정으로 Flyway가 만들어서, 테이블 주인도 이 계정이에요.
- 비밀번호는 VM의 `/opt/kkulevel/secrets/` 파일로 받아요 (compose `secrets`). 레포와 이미지에는 들어가지 않아요.
- 데이터는 이름 있는 볼륨(`pgdata`)에 있어서 컨테이너를 다시 만들어도 남아요. 볼륨을 지우면(`down -v`) 운영 데이터가 모두 사라지니 VM에서는 쓰지 않아요.
- `dev`에 병합한 뒤 배포 워크플로를 실행하면 새 마이그레이션이 적용돼요. 번호가 더 큰 마이그레이션이 이미 적용됐으면 작은 번호는 적용되지 않고 배포가 실패해요 (위 "테이블과 마이그레이션").
