# DB (PostgreSQL) 설정

**테이블은 직접 만들지 않아요.** 앱이 시작할 때 Flyway가 `src/main/resources/db/migration/`의 마이그레이션을 번호 순서대로 적용해요.
빈 DB에 처음 띄우면 아래 테이블이 모두 생기고, 이미 적용된 마이그레이션은 건너뛰어요 (`flyway_schema_history`에 기록돼요).
사람이 할 일은 **PostgreSQL을 띄우고 접속 정보(환경 변수)를 넣는 것**뿐이에요.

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
| V11 | `appointment_feedbacks` (열려 있는 #72) | feedback | 손의권 |
| V12 | `users` | auth | 김준엽 |
| V13 | `onboarding_ratings` | onboarding | 김준엽 |

- 번호는 병합 순서와 같게 올라가야 해요. 더 큰 번호가 이미 적용된 DB에는 Flyway가 작은 번호를 나중에 적용하지 않고 검증 오류를 내요. PR을 올리기 전에 `dev`와 열린 PR의 번호를 확인해요.
- 새 테이블은 **다음 빈 번호**로 마이그레이션을 추가해요. 이미 병합된 파일은 고치지 않아요 (서버 컨벤션 §6).
- `users`가 생겼으니 `user_id`, `creator_id` 같은 컬럼에 외래키를 걸 수 있어요. 각 담당이 새 마이그레이션으로 `ALTER TABLE ... ADD CONSTRAINT ... REFERENCES users (id)`를 추가해요. `TestTokens.bearer(userId)`로 만든 사용자는 `users`에 없으니, 외래키를 건 테이블의 테스트는 실제로 가입시킨 사용자(`POST /auth/oauth/kakao` + `TestIdTokens`)를 써요.

## 내 PC (local 프로필)

```sh
cd server
cp .env.example .env                        # 처음 한 번. DB_USERNAME, DB_PASSWORD 등을 채워요
docker compose -f compose.local.yml up -d   # PostgreSQL 18 (127.0.0.1:5432, 볼륨 postgres-data)
./gradlew bootRun                           # 시작하면서 마이그레이션이 적용돼요
```

- `.env`의 `DB_URL`은 `jdbc:postgresql://localhost:5432/kkulevel`이에요 (`compose.local.yml`의 `POSTGRES_DB`).
- 소셜 로그인을 써 보려면 `KAKAO_CLIENT_IDS`, `GOOGLE_CLIENT_IDS`를 채워요. 비어 있으면 그 로그인만 503이고 앱은 떠요. 이메일 가입·로그인은 설정 없이 돼요.
- DB를 처음부터 다시 만들려면 `docker compose -f compose.local.yml down -v` (볼륨까지 지워요).

## 테스트

`./gradlew check`가 Testcontainers로 PostgreSQL 18 컨테이너를 띄우고 같은 마이그레이션을 적용해요. Docker만 켜져 있으면 돼요.
`FullFlowTest`가 가입 → 착장 조회 → 평가 → 내 정보(`onboarded`) → 로그아웃을 실제 DB로 한 번에 확인해요.

## VM (prod 프로필, 배포용 Compose #10에서 할 일)

배포용 Compose를 만들 때 아래처럼 해요 (서버 컨벤션 §7).

1. `postgres:18-alpine` 컨테이너를 내부 네트워크(`internal: true`)에만 붙이고, 포트를 밖으로 열지 않아요.
2. 데이터는 이름 있는 볼륨에 둬서 컨테이너를 다시 만들어도 남게 해요.
3. 앱 접속 계정은 superuser가 아닌 **앱 전용 계정**으로 만들어요. 처음 한 번만 도는 초기화 스크립트(`/docker-entrypoint-initdb.d/`)에서:
   ```sql
   CREATE ROLE kkulevel_app LOGIN PASSWORD '<compose secret에서>' NOSUPERUSER NOCREATEDB NOCREATEROLE;
   CREATE DATABASE kkulevel OWNER kkulevel_app;
   REVOKE ALL ON DATABASE kkulevel FROM PUBLIC;
   ```
   앱이 시작할 때 이 계정으로 Flyway가 테이블을 만들어서, 테이블 주인도 이 계정이에요.
4. 비밀번호는 compose `secrets`로 넣고, 앱에는 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`로 전달해요.
5. 백업: `docker compose exec postgres pg_dump -U kkulevel_app kkulevel > backup.sql` (데모 전에 한 번).
