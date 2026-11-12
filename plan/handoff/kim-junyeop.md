# Handoff · 김준엽 (인증 · 온보딩 · 인프라)

## 맡는 것

- **화면 (Flutter):** 01-A 로그인, 01-B 회원가입, 02-0 온보딩 안내, 02 기준 착장 평가, 02-9 온보딩 완료
- **서비스:** `auth` — 회원가입·로그인, JWT 발급, 내 정보, 온보딩 평가 저장
- **인프라:** docker compose, reverse proxy, GitHub Actions 배포를 compose 기준으로 변경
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
| PUT | `/onboarding/ratings` | `{ratings: [{outfit_id, score}]}` 전체를 덮어쓰기 저장 → scale 서비스 `POST /internal/scales/{user_id}/fit` 호출. 422가 오면 앱에 재평가 요청 |

## 정할 것

| 언제 | 내용 | 같이 정할 사람 |
|---|---|---|
| W10 | **JWT 인증 방식** (아래 초안) | 전원 |
| W10 | DB 공용 여부와 테이블 소유 규칙 | 이종원 (주도) |
| W10 | API 공통 규칙 (PLAN §5) | 손의권 (주도), 전원 |
| W10 | 서비스별 언어·프레임워크·포트 표 받아서 PLAN §5에 추가 | 전원 |
| 나중에 | nginx 경로 prefix 세부, auth API 경로·필드 | — |
| 팀 전체 | 기준 착장 개수와 선정 (PLAN §9 #6) | 전원 |

## JWT 규칙 초안 (W10에 먼저 확정해서 공유)

- 알고리즘·secret: HS256, `JWT_SECRET` 환경 변수를 모든 서비스가 공유
- payload: `sub`(user_id), `exp`
- 다른 서비스는 검증만 하고, 토큰 발급과 갱신은 auth만 해요.

## 인프라

- [ ] `docker-compose.yml`: proxy(nginx), auth, appointment, scale, notify-photo, postgres, 사진 볼륨
- [ ] nginx 경로 라우팅: `/auth`, `/users`, `/onboarding` → auth / `/appointments` → appointment / `/scale` → scale / `/photos`, `/feedback`, `/devices`, `/notifications` → notify-photo
- [ ] `/internal/*`은 proxy에서 외부로 노출하지 않음
- [ ] `.github/workflows/deploy.yml`을 rsync+systemd에서 VM의 `docker compose up -d --build`로 변경
- [ ] `.env.example`에 공용 환경 변수 정리 (`JWT_SECRET`, `DATABASE_URL`, FCM 키 경로 등)

## 맞물리는 사람

- **이종원:** DB 스키마·시드(`reference_outfits`)를 받고, 온보딩 저장 후 스케일 학습 API를 호출
- **전원:** JWT 규칙과 compose 서비스명·포트를 W10 안에 공유
- **손의권:** 프로필 사진 업로드는 사진 서비스 업로드 API를 같이 쓸지 결정

## 완료 기준

- [ ] 새 계정으로 가입 → 온보딩 → 홈까지 앱에서 진행되고, `onboarding_ratings`와 `user_scales`에 값이 생김
- [ ] 재평가하면 기존 점수가 덮어써지고 스케일이 다시 계산됨
- [ ] 잘못된 토큰으로 다른 서비스를 호출하면 401
- [ ] main에 머지하면 VM에 compose로 배포됨
