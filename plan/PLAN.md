# 꾸레벨 (KkuLevel) 기획안

> 2026-11-12 팀 회의 결정 반영본. 담당별 작업은 [`handoff/`](./handoff/)를 보세요.
> 서버 구조는 이후 Issue #6에서 **Spring Boot 앱 하나**로 바뀌었어요 (§3, §5).
> **(제안)** 이 붙은 항목은 회의에서 확정되지 않은 초안이에요. 바꾸려면 Issue나 PR로 논의해요.

## 1. 한 줄 요약

만나는 사람끼리 꾸밈 정도를 맞춰 주는 앱이에요. 같은 옷차림이어도 사람마다 "꾸민 정도" 점수가 달라요. 그래서 각자의 선택 레벨을 **공통 스케일**로 바꿔 계산한 뒤, 결과를 다시 **각자의 스케일**로 돌려서 보여 줘요. 예를 들면 "오늘은 너 기준 4"처럼요.

## 2. 핵심 흐름

```
가입 → 온보딩(기준 착장 평가) → 홈
     → 약속 생성 → 초대 코드 공유 → 참여자 입장
     → 각자 레벨 입력(비공개) → 전원 제출 시 결과 계산 → 결과 푸시
     → 약속 다음 날 피드백 요청 → 내 스케일 보정
```

## 3. 확정 사항 (11/12 회의)

| 항목 | 결정 |
|---|---|
| 꾸밈 척도 | **1~5** (기준 착장 평가, 레벨 입력, 결과, 레벨 사진 모두 동일) |
| 구간 설명 문구 | 레벨 1~5에 하나씩, 1 "집 앞 편의점" ~ 5 "꾸꾸꾸꾸꾸" (가운데 문구는 추후 확정) |
| 기준 착장 | 시스템이 준비한 착장으로 온보딩. 레벨당 3장, 총 15장 (#37) |
| 기준 착장 이미지 | 개발·시연에는 현재 모은 레퍼런스를 사용하고, 실제 배포 때 저작권을 재검토 |
| 기준 착장 재평가 | 덮어쓰기 (이력 보관 안 함) |
| 레벨 사진 | **레벨당 최대 3장** (최대 15장) |
| 공통 레벨 계산 | **평균** (인원수와 무관) |
| 결과가 나오는 시점 | **전원 제출 시**. 제출하지 않은 사람이 있으면 만든 사람이 결과를 낼 수 있음 (#36) |
| 피드백 | 약속 하나당 참여자 전원에게 요청. 비교 대상은 **그룹 전체** ("상대들이 나보다 더/비슷/덜") |
| 약속 입장 방식 (MVP) | **초대 코드**로 입장. 친구 기능은 확장 범위 |
| 다른 참여자의 선택 레벨 비공개 | 화면에서 숨기는 걸로는 부족해서 **서버에서** 막아야 함. 어디서 막을지는 미정 |
| 클라이언트 | **Android 전용 Kotlin + Jetpack Compose**. 12/15까지 Flutter 앱에서 옮겨요 ([kotlin-migration.md](./kotlin-migration.md)) |
| 서버 | **Spring Boot 앱 하나**를 GCP VM 1대에서 실행. 담당은 기능 패키지로 나눔 (Issue #6에서 변경. 이전: 담당자별 서비스 4개, 언어 자유) |
| 기능 분할 | **auth · onboarding**(김준엽) · **appointment**(최서준, 약속 CRUD 포함) · **scale**(이종원) · **feedback · photo · notify**(손의권) |
| 푸시 | Firebase Cloud Messaging (FCM) |

## 4. 범위

일정: 데모 **12/08 (W14)**, 예비 **12/15 (W15)**.
과제 필수 요건은 로그인·사용자 관리, 데이터 CRUD, 핵심 로직 직접 구현, GitHub 코드 관리예요.

### MVP (데모 필수)

| 화면 | 이름 | 담당 |
|---|---|---|
| 01-A, 01-B, 01-C | 이메일 로그인·회원가입, 소셜 로그인(카카오/구글), 닉네임 설정 | 김준엽 |
| 02-0, 02, 02-9 | 온보딩 안내, 기준 착장 평가, 완료 요약 | 김준엽 |
| 03 | 홈 (약속 목록) | 최서준 |
| 04, 04-B | 약속 생성, 초대 수락(코드 입장) | 최서준 |
| 05, 05-B | 레벨 입력, 제출 후 대기 | 최서준 |
| 06 | 결과 | 최서준 |
| 10 | 약속 상세 (수정·취소) | 최서준 |
| 04-C | 알림 권한 요청 | 손의권 |
| 07-A, 07-B | 피드백 푸시, 약속 후 피드백 | 손의권 |
| 08-A ~ 08-D | 마이페이지, 레벨 사진 관리·추가·등록 | 손의권 |
| (화면 없음) | 스케일 학습, 공통 레벨 계산, 결과 트리거, 피드백 보정 | 이종원 |

### 확장 (시간이 남으면)

- 애플 소셜 로그인
- 09 친구 목록·추가, 친구 코드로 초대
- 11 알림 목록, 12 설정 (알림 종류별 on/off)
- 레벨 사진 소셜 공간 (다른 사람 사진 가져오기, 투표)

## 5. 시스템 구성

```
Android 앱 ──HTTPS/JSON──▶ Spring Boot 앱 (server/, 기능 패키지로 나눔)
                              ├─ auth, onboarding        (김준엽)  /auth, /users, /onboarding
                              ├─ appointment             (최서준)  /appointments
                              ├─ scale                   (이종원)  /scale, 계산 로직
                              ├─ feedback, photo, notify (손의권)  /photos, /feedback, /devices, /notifications
                              └─ friend                  (이종원)  /friends (확장)
                           PostgreSQL (1개)              사진 볼륨
                           FCM ◀── notify
```

- 서버는 Spring Boot 앱 하나예요. 담당은 기능 패키지로 나누고, 앱은 base URL 하나만 알면 돼요. 서버 개발 규칙은 [`server/docs/conventions.md`](../server/docs/conventions.md)에 있어요.
- **(제안)** DB는 PostgreSQL 하나를 쓰고, **테이블마다 쓰기 담당 기능을 하나로** 정해요(§6의 `소유`). 다른 기능의 데이터가 필요하면 그 기능의 Service를 호출하는 게 원칙이에요.
- 인증은 **Spring Security + 서버 세션**(Spring Session JDBC)이에요. 로그인(이메일·카카오·구글)하면 auth 기능이 세션을 만들고 세션 ID를 `access_token`으로 줘요. 공통 보안 필터가 모든 요청에서 세션을 확인하고, 로그아웃·탈퇴는 바로 반영돼요. 계약은 [`docs/auth-contract.md`](../docs/auth-contract.md)에 있어요 (#78).
- 기능 사이의 호출은 HTTP가 아니라 앱 안의 Service 메서드 호출이에요. 주고받는 값은 [`docs/internal-api.md`](../docs/internal-api.md)의 예시를 따라요.
- VM에서는 Docker Compose로 proxy(Caddy, HTTPS)·Spring Boot 앱·PostgreSQL 세 컨테이너를 띄워요. jar는 GitHub Actions에서 빌드하고, 테스트와 보안 검사를 통과해야 배포해요.
- 서버 뼈대는 이종원이 만들고, 스키마는 Flyway 마이그레이션으로 관리해요.

### API 공통 규칙 (제안)

- JSON 필드는 `snake_case`, 시각은 ISO 8601 (`+09:00` 포함).
- 인증: `Authorization: Bearer <access_token>`
- 에러: HTTP 상태 코드 + `{"error": {"code": "APPOINTMENT_NOT_FOUND", "message": "..."}}`
- 목록 응답: `{"items": [...]}`
- 서버는 헬스 체크로 `GET /actuator/health`를 제공해요.

## 6. 데이터 모델

`PK`=기본키, `UQ`=유니크 조건. 레벨과 점수는 모두 1~5 정수예요.

**사용자** · 소유: auth

| 테이블 | 컬럼 | 비고 |
|---|---|---|
| `users` | id PK, email UQ, password_hash, login_type(`email`/`kakao`/`google`/`apple`), nickname, profile_image_path, friend_code UQ, created_at, deleted_at | MVP는 `email`만 사용 |

**온보딩** · 소유: onboarding (`reference_outfits`는 시드 데이터)

| 테이블 | 컬럼 | 비고 |
|---|---|---|
| `reference_outfits` | id PK, image_path, level(1~5), display_order, tags | `level`이 착장의 기준 레벨 |
| `onboarding_ratings` | user_id, outfit_id, score(1~5), rated_at | UQ(user_id, outfit_id), 재평가 시 덮어씀 |
| `level_labels` | level PK(1~5), label | 구간 설명 문구 |

**스케일** · 소유: scale

| 테이블 | 컬럼 | 비고 |
|---|---|---|
| `user_scales` | user_id PK, a, b, feedback_offset, updated_at | §7 참고 |

**약속** · 소유: appointment

| 테이블 | 컬럼 | 비고 |
|---|---|---|
| `appointments` | id PK, creator_id, title, starts_at, place(nullable), invite_code UQ, status(`collecting`/`resulted`/`cancelled`/`done`), common_score(공통 스케일, nullable), resulted_at, created_at | |
| `appointment_participants` | appointment_id, user_id, status(`joined`/`declined`), selected_level(1~5, nullable), submitted_at, result_level(1~5, nullable), joined_at | UQ(appointment_id, user_id). **`selected_level`은 본인 외에는 응답에 넣지 않음** |

**피드백·사진·알림** · 소유: feedback · photo · notify

| 테이블 | 컬럼 | 비고 |
|---|---|---|
| `appointment_feedbacks` | appointment_id, user_id, answer(`more`/`similar`/`less`), created_at | UQ(appointment_id, user_id). "상대들이 나보다 더/비슷/덜" |
| `level_photos` | id PK, user_id, level(1~5), slot(1~3), image_path, thumb_path, created_at, updated_at | **UQ(user_id, level, slot)**. `updated_at`은 사진을 교체하면 바뀌어요. 사진 URL의 버전(`?v=`)으로 써서 앱 이미지 캐시를 무효화해요 |
| `device_tokens` | user_id, token UQ, platform(`ios`/`android`), updated_at | |
| `notifications` | id PK, user_id, type(`submitted`/`result`/`feedback_request`/`friend_request`), appointment_id(친구 요청이면 null), title, body, read_at, created_at | 11 화면은 확장이지만 발송 기록용으로 MVP에서도 저장. `title`, `body`는 보낸 푸시 문구 그대로 (#19). 친구 요청은 확장 (#297). 초대(`invite`)는 보내지 않음 |
| `notification_settings` | user_id PK, submitted, result, feedback_request, friend_request, updated_at | 확장 (12 설정). 줄이 없으면 모두 켬. 끈 종류도 `notifications`에는 기록하고 푸시만 보내지 않음 (#274) |

**친구** · 소유: friend (확장)

| 테이블 | 컬럼 | 비고 |
|---|---|---|
| `friendships` | id PK, user_id, friend_id, status(`pending`/`accepted`/`blocked`), created_at | 두 사람 사이에 행 하나 (UQ(LEAST, GREATEST)). `user_id`는 요청한(차단한) 사람. #273 |

## 7. 알고리즘 (현재안, 이종원 확정 예정)

1. **스케일 학습 (온보딩):** 기준 착장마다 (기준 레벨 x, 내 점수 y) 쌍이 생겨요. 수축 최소제곱으로 `y = a·x + b`를 맞춰 a, b를 구해요: `a = (Sxy + 5) / (Sxx + 5)`, `b = ȳ − a·x̄` (#44).
2. **공통 레벨 (약속):** 각자의 선택 레벨을 공통 스케일로 바꿔요: `x = (y − b − feedback_offset) / a`. 그 값들을 **평균**해서 `common_score`로 저장해요.
3. **결과 레벨 (내 스케일):** `result_level = round(a·common_score + b + feedback_offset)`을 1~5 범위로 잘라요. 반올림은 0.5를 올리고, 2번의 x는 1~5를 벗어나도 자르지 않아요 (#35). 같은 약속이어도 사람마다 결과 숫자가 다를 수 있어요.
4. **피드백 보정:** "상대들이 나보다 더 꾸몄어"가 반복되면 `feedback_offset`을 올려요. "덜"이면 내려요. 한 번에 0.2씩 움직이고 −1.0~+1.0 안에 머물러요. 기준 착장을 재평가하면 0으로 되돌려요 (#35).

a가 0.3보다 작으면 학습할 수 없다고 보고 재평가를 요청해요 (#20).

## 8. 알림 종류

| 종류 | 언제 | 누구에게 | 트리거 |
|---|---|---|---|
| 레벨 입력 완료 | 누군가 제출 | 다른 참여자 ("2/3") | appointment → notify |
| 결과 | 전원 제출로 결과 계산 직후 | 참여자 전원 | appointment → notify |
| 피드백 요청 | 약속 다음 날 오전 | 참여자 전원 | feedback의 스케줄러 → notify |
| 친구 요청 (확장) | 친구 코드로 새 요청을 보냈을 때 | 요청을 받은 사람 | friend → notify |

초대 코드로 입장하기 때문에 약속 초대 푸시가 없어요. 코드는 카톡 등으로 직접 공유해요. 이벤트·소식 푸시도 보내지 않아요 (#297). 종류별 규칙은 [정책서](../docs/policy.md) 6장에 있어요.

## 9. 미결 사항 → Issue로 관리

| # | 내용 | 담당 |
|---|---|---|
| 1 | 전원 제출 전에 누군가 입력하지 않을 때 결과를 어떻게 낼지 (마감 시각, 만든 사람이 강제로 결과 보기 등) | 이종원 · 최서준 |
| 2 | 내 점수가 전부 같아서 a=0이 되는 경우, 변환한 레벨이 1~5를 벗어날 때 처리, 피드백 보정량 | 이종원 |
| 3 | 다른 참여자의 선택 레벨 비공개를 어디서 막을지 (제안: 응답 DTO에 필드를 두지 않음. 서버 컨벤션 §5) | 이종원 · 최서준 |
| 4 | 예약 알림 스케줄러(피드백 요청 등)를 누가 만들지 (앱 안의 스케줄 작업으로 구현) | 이종원 · 손의권 |
| 5 | 사진 리사이즈·썸네일 규칙과 저장 위치 (VM 볼륨 vs 오브젝트 스토리지) | 손의권 |
| 6 | 기준 착장 개수 (레벨당 1장 vs 3장)와 착장 선정 | 팀 전체 |
| 7 | Docker Compose 구성(앱 + PostgreSQL), 배포 워크플로 변경 | 김준엽 (DevOps) |

## 10. 검증 계획

- **전체 흐름:** 계정 3개로 가입 → 온보딩 → 약속 생성 → 코드로 입장 → 입력 → 결과 → 피드백
- **알고리즘:** 일부러 기준이 다른 가짜 사용자를 만들어 결과 숫자가 기대대로 나오는지 확인
- **예외:** 한 명이 입력하지 않을 때, 약속이 취소될 때, 레벨 사진이 없을 때, 다른 사람의 선택 레벨이 API 응답에 섞여 나오지 않는지
