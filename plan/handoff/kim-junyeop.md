# Handoff · 김준엽 (인증 · 온보딩 · 인프라)

## 맡는 것

- **화면 (Flutter):** 01-A 로그인, 01-B 회원가입, 02-0 온보딩 안내, 02 기준 착장 평가, 02-9 온보딩 완료
- **서버 기능:** `auth`, `onboarding` — 회원가입·로그인, JWT 발급, 내 정보, 온보딩 평가 저장
- **인프라:** Docker Compose 구성(Spring Boot 앱 + PostgreSQL), GitHub Actions 배포 변경 (PLAN §9 #7)
- **소유 테이블:** `users`, `onboarding_ratings` (`reference_outfits`, `level_labels`는 읽기)

## 화면별 요구사항

| 화면 | 핵심 동작 |
|---|---|
| 01-A | 이메일·비밀번호 로그인. 성공하면 토큰을 저장하고, 온보딩을 안 했으면 02-0, 했으면 03 홈으로 이동 |
| 01-B | 이메일, 비밀번호, 닉네임, 약관 동의(필수). 가입 후 02-0으로 이동 |
| 02-0 | 안내 문구. "착장 N개를 보고 1~5로 골라 주세요" (Figma에는 아직 8개, 1~10으로 적혀 있어서 수정 필요) |
| 02 | 모든 사용자에게 같은 착장 세트를 같은 순서로 보여 줌. 슬라이더 1~5, 처음엔 값이 비어 있고 한 번 움직여야 [다음] 활성화. 숫자 아래 구간 문구 표시 |
| 02-9 | "내 기준 완성" 요약. 초대 코드로 들어온 사용자는 버튼이 [초대받은 약속 보기](→ 04-B)로 바뀜 |

마이페이지(08-A)의 [기준 레벨 다시 매기기]는 02를 처음부터 다시 진행하고, 기존 점수를 덮어써요.

## API (제안)

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/auth/signup` | `{email, password, nickname}` → `{access_token, user}` |
| POST | `/auth/login` | `{email, password}` → `{access_token, user}` |
| GET | `/users/me` | 내 정보 + `onboarded` 여부 |
| PATCH | `/users/me` | 닉네임, 프로필 사진 경로 수정 |
| DELETE | `/users/me` | 탈퇴 (`deleted_at` 설정) |
| GET | `/onboarding/outfits` | 기준 착장 목록 `[{id, image_url, tags, display_order}]`. **기준 레벨은 응답에 넣지 않음** (평가가 기준 레벨 쪽으로 쏠리지 않게) |
| PUT | `/onboarding/ratings` | `{ratings: [{outfit_id, score}]}` 전체를 덮어쓰기 저장 → `ScaleService.fit(userId, pairs)` 호출. 학습 불가(`SCALE_NOT_FITTABLE`, 422)면 앱에 재평가 요청 |

## 정할 것

| 언제 | 내용 | 같이 정할 사람 |
|---|---|---|
| W10 | **JWT 인증 방식** (아래 초안) | 전원 |
| W10 | DB 공용 여부와 테이블 소유 규칙 | 이종원 (주도) |
| W10 | API 공통 규칙 (PLAN §5) | 손의권 (주도), 전원 |
| 나중에 | auth API 경로·필드 | — |
| 팀 전체 | 기준 착장 개수와 선정 (PLAN §9 #6) | 전원 |

## JWT 규칙 초안 (W10에 먼저 확정해서 공유)

- 알고리즘·secret: HS256, `JWT_SECRET` 환경 변수 (서버가 앱 하나라 여러 서비스가 공유할 필요가 없어요)
- payload: `sub`(user_id), `exp`
- 토큰 발급과 갱신은 auth 기능만 하고, 검증은 서버의 공통 필터가 해요.

## 인프라

- [ ] `server/Dockerfile`과 Compose 파일: Spring Boot 앱, postgres, DB·사진 볼륨 (서버 컨벤션 §7)
- [x] 서버 CI: `ci.yml`을 지우고 `server-ci.yml`에서 `./gradlew check` 실행 (#11)
- [ ] `.github/workflows/deploy.yml`을 rsync+systemd(FastAPI)에서 "Actions에서 jar 빌드 → VM으로 전송 → `docker compose up -d`"로 변경
- [x] `server/.env.example`에 환경 변수 정리 (#11) (`JWT_SECRET`, DB 접속 정보, FCM 키 경로 등)

## 맞물리는 사람

- **이종원:** DB 스키마·시드(`reference_outfits`)를 받고, 온보딩 저장 후 스케일 학습(`ScaleService.fit`)을 호출
- **전원:** JWT 규칙을 W10 안에 공유
- **손의권:** 프로필 사진 업로드는 `photo` 기능의 업로드 API를 같이 쓸지 결정

## 완료 기준

- [ ] 새 계정으로 가입 → 온보딩 → 홈까지 앱에서 진행되고, `onboarding_ratings`와 `user_scales`에 값이 생김
- [ ] 재평가하면 기존 점수가 덮어써지고 스케일이 다시 계산됨
- [ ] 잘못된 토큰으로는 어떤 API를 호출해도 401
- [ ] main에 머지하면 VM에 배포됨
