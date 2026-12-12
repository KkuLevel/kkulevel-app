# 꾸레벨 auth 계약 (Auth Contract)

- **버전:** v0.3.4 (구현 기준: #79 세션, #109 auth, #110 onboarding, #140 동시 첫 로그인, #161 레벨별 기준 착장, #299 이메일·비밀번호 변경, #315 지금 비밀번호 틀린 횟수 제한)
- **담당:** 김준엽 (`auth` 패키지)
- **읽는 사람:** 최서준(`appointment`), 이종원(`scale`, DB 스키마), 손의권(`notify`·`photo`, Android `core/`)
- **기준:** B안 모놀리스 (이슈 #6). 공통 규칙은 [PLAN §5](../plan/PLAN.md), 앱 규칙은 [`android-app/docs/conventions.md`](../android-app/docs/conventions.md)를 따라요.
- **바꾸는 법:** API, 토큰, 에러 코드를 바꿀 때는 이 문서를 먼저 고치고, 영향받는 사람을 PR 리뷰어로 지정해요.

> **확정:** 인증은 **Spring Security + 서버 세션**(Spring Session JDBC)이에요. JWT는 쓰지 않아요 (팀 논의 2026-11-18, §8 Q2).
> 로그인은 **이메일과 소셜(카카오·구글)을 모두 지원**해요 (§8 Q1).

---

## 1. 구조

```
앱 ──카카오·구글 SDK──▶ 제공자 (ID Token 발급)
   │
   └──HTTPS──▶ Caddy (443) ──▶ app (Spring Boot, Kotlin)
                                 ├─ auth         이메일·소셜 로그인, 세션 발급, 내 정보
                                 ├─ onboarding   기준 착장 평가 → scale 학습
                                 ├─ appointment · scale · notify · photo
                                 └─ Spring Security가 모든 요청의 세션을 확인
                               postgres (users, onboarding_ratings, spring_session ...)
```

- 토큰은 앱 하나의 Spring Security가 확인해요. 다른 패키지는 토큰을 직접 읽지 않고, 인증된 **사용자 ID**만 써요.
- [`internal-api.md`](./internal-api.md)의 `/internal/*`은 HTTP가 아니라 패키지 간 메서드 호출로 바뀌어요. auth가 쓰는 건 1번(스케일 학습)이에요.

### 1.1 다른 패키지와 맞물리는 곳 (제안)

| 용도 | 방법 |
|---|---|
| 현재 사용자 ID | Controller 파라미터 `@LoginUser userId: Long` (`common/auth`) |
| 사용자 요약 (닉네임, 프로필 사진) | auth의 조회 서비스 메서드 (예: `UserQueryService.findSummaries(ids)`). `users` 테이블에 직접 쓰지 않아요 |
| 스케일 학습 (onboarding → scale) | 평가 저장 후 `ScaleService.fit(userId, pairs)` 호출 (같은 트랜잭션) |
| 온보딩 여부 | `ScaleService.hasScale(userId)` → 응답의 `onboarded` |

## 2. API

prefix 없음 · JSON `snake_case` · 시각은 ISO 8601 (`+09:00`) · 인증은 `Authorization: Bearer <access_token>`

| 메서드 | 경로 | 인증 | 내용 |
|---|---|---|---|
| POST | `/auth/oauth/{provider}` | ✗ | ID Token으로 로그인 (처음이면 가입). `provider`: `kakao`, `google` |
| POST | `/auth/signup` | ✗ | 이메일 가입 (01-B) → 201, 바로 로그인 |
| POST | `/auth/login` | ✗ | 이메일 로그인 (01-A) |
| POST | `/auth/logout` | ✓ | 현재 세션 삭제 → 204 |
| GET | `/users/me` | ✓ | 내 정보 + `onboarded` |
| PATCH | `/users/me` | ✓ | 닉네임, 프로필 사진 경로, 약관 동의 |
| DELETE | `/users/me` | ✓ | 탈퇴 → 204 |
| PUT | `/users/me/email` | ✓ | 이메일 변경 (12, 이메일 가입 계정만) |
| PUT | `/users/me/password` | ✓ | 비밀번호 변경 (12, 이메일 가입 계정만) → 204, 다른 기기 로그아웃 |
| GET | `/onboarding/outfits` | ✓ | 기준 착장 목록 + 레벨 구간 문구 (**기준 레벨은 응답에 넣지 않음**) |
| GET | `/onboarding/outfits/{id}/image` | ✓ | 기준 착장 이미지 |
| GET | `/onboarding/level-outfits` | ✓ | 05·06에서 내 사진 대신 보여 줄 레벨별 기준 착장 (내가 그 점수를 준 착장) |
| PUT | `/onboarding/ratings` | ✓ | 평가 전체 덮어쓰기 → 스케일 학습 → `mean_offset` |
| GET | `/actuator/health` | ✗ | 헬스 체크 |

v0.1에 있던 `refresh`, `friends`, `/.well-known/jwks.json`, 내 평가 조회(`GET`)는 없어요.
로그인·가입 API(`/auth/oauth/**`, `/auth/login`, `/auth/signup`)와 지금 비밀번호를 받는 `PUT /users/me/email`·`PUT /users/me/password`는 IP마다 합쳐서 1분에 10번까지예요. 넘으면 429 `RATE_LIMITED` + `Retry-After`(초).
`PUT /users/me/email`·`PUT /users/me/password`는 계정마다 지금 비밀번호를 틀린 횟수도 따로 세요 (§2.2.1).

### 2.1 로그인 · `POST /auth/oauth/{provider}`

요청:

```json
{ "id_token": "<제공자 SDK가 준 ID Token>", "nonce": "<로그인할 때 쓴 nonce>" }
```

응답 `200`:

```json
{
  "access_token": "<세션 토큰>",
  "token_type": "Bearer",
  "user": { "id": 42, "nickname": "준엽", "onboarded": false, "is_new": true }
}
```

- `is_new`: 이번 요청에서 계정이 처음 만들어졌으면 `true`예요. 앱은 01-C 닉네임 설정·약관 동의로 보내요 (§8 Q7).
  - 같은 계정으로 첫 로그인이 동시에 와도(버튼을 두 번 누른 경우) 계정은 하나만 생기고 모두 `200`이에요. `is_new: true`는 그중 한 응답에만 가요 (#140).
- 소셜로 처음 가입하면 `nickname`이 `null`이에요.
- `nonce`를 보냈으면 ID Token의 `nonce`와 같아야 해요. 안 보냈는데 ID Token에 `nonce`가 있어도 거절해요 (§8 Q3).
- 서버는 **검증된 ID Token의 클레임만** 써요. 바디에 `email`, `nickname` 같은 값을 보내도 무시해요.
- 실패: 400 `INVALID_REQUEST` · `AUTH_PROVIDER_UNSUPPORTED`, 401 `AUTH_ID_TOKEN_INVALID`, 429 `RATE_LIMITED`, 503 `AUTH_PROVIDER_UNAVAILABLE`(서버에 그 제공자 client id가 없거나 JWKS를 못 가져옴)

### 2.1.1 이메일 가입·로그인 · `POST /auth/signup`, `POST /auth/login`

가입 요청 → `201`, 응답은 §2.1과 같아요 (`is_new: true`, `onboarded: false`):

```json
{ "email": "a@example.com", "password": "8~64자, UTF-8 72바이트 이하", "nickname": "2~10자", "terms_agreed": true }
```

로그인 요청 → `200`, 응답은 §2.1과 같아요:

```json
{ "email": "a@example.com", "password": "..." }
```

- 비밀번호는 bcrypt로 해시해요 (`DelegatingPasswordEncoder`). bcrypt는 72바이트까지만 받아서, 64자 안이어도 UTF-8로 72바이트가 넘으면(한글 25자 이상) 400 `INVALID_REQUEST`예요.
- 닉네임은 `PATCH /users/me`와 같이 앞뒤 공백을 지운 뒤 2~10자여야 해요. 지운 값으로 저장해요.
- 로그인 실패는 이메일이 없어도, 비밀번호가 틀려도 똑같이 401 `AUTH_INVALID_CREDENTIALS`예요 (계정이 있는지 알려 주지 않아요).
- 같은 이메일로 다시 가입하면 409 `AUTH_EMAIL_TAKEN`. 이메일 중복은 이메일 가입끼리만 봐요. 소셜 계정과 합치지 않아요.
- `terms_agreed`가 `true`가 아니면 400 `INVALID_REQUEST`.

### 2.2 내 정보

`GET /users/me` 응답 `200`:

```json
{ "id": 42, "nickname": "준엽", "profile_image_path": "photos/42/profile.jpg", "login_type": "kakao", "email": null, "onboarded": true, "terms_agreed": true }
```

- `login_type`: `email`, `kakao`, `google`
- `email`: 이메일로 가입한 계정(`login_type: email`)만 가입한 이메일이 있어요. 소셜 계정은 `null`이에요 (§6).
- `onboarded`: 스케일이 만들어졌으면 `true`예요 (평가 저장과 학습이 함께 성공한 경우, §2.3).
- 값이 없는 필드(`nickname`, `profile_image_path`)는 `null`이에요.

`PATCH /users/me` 요청 (둘 다 선택):

```json
{ "nickname": "새닉네임", "profile_image_path": "photos/42/profile.jpg", "terms_agreed": true }
```

- 응답은 `GET /users/me`와 같은 형식이에요. 보낸 필드만 바꾸고, 이 세 필드 말고는 보내도 무시해요.
- 닉네임은 앞뒤 공백을 지운 뒤 2~10자예요 (Figma 01-C 도움말 "2~10자"). 지운 값으로 저장하고, 아니면 400 `INVALID_REQUEST`예요.
- `terms_agreed: true`면 동의 시각(`users.terms_agreed_at`)을 남겨요. 01-C가 닉네임과 같이 보내요.

`DELETE /users/me` → `204`

- `deleted_at`을 설정하고, 그 사용자의 **모든 세션을 삭제**해요 (모든 기기 로그아웃).
- `provider_sub`, 이메일, 비밀번호 해시, 프로필 사진 경로는 지워요. 닉네임은 다른 사람의 지난 약속 기록에 남도록 그대로 둬요.
- 같은 트랜잭션에서 그 사용자의 친구 관계·요청·차단, 기기 토큰, 알림 설정, 레벨 사진(파일은 커밋 뒤)을 지워요 ([`internal-api.md`](./internal-api.md) §9, #296).
- 같은 소셜 계정·이메일로 다시 로그인·가입하면 새 계정이에요 (§8 Q4).

### 2.2.1 이메일·비밀번호 변경 · `PUT /users/me/email`, `PUT /users/me/password`

12 설정의 계정 줄에서 써요. **이메일로 가입한 계정만** 바꿀 수 있고, 둘 다 지금 비밀번호를 같이 보내요 (#299).

`PUT /users/me/email` 요청 → `200`, 응답은 `GET /users/me`와 같아요 (바뀐 `email`):

```json
{ "email": "new@example.com", "current_password": "..." }
```

- 이메일은 가입과 같이 검사하고(비어 있지 않은 이메일 형식, 320자 이하) 소문자로 바꿔 저장해요. 대소문자만 다른 이메일은 같은 이메일로 봐요.
- 지금과 같은 이메일이면 400 `INVALID_REQUEST`, 이미 가입된 이메일이면 409 `AUTH_EMAIL_TAKEN`이에요. 동시에 같은 이메일로 바꾸거나 가입해서 DB 유니크 인덱스에 걸려도 409예요.
- 중복 확인은 비밀번호를 확인한 뒤에 해요. 비밀번호 없이 다른 사람의 가입 여부를 알 수 없게요.
- 세션은 그대로예요.

`PUT /users/me/password` 요청 → `204`:

```json
{ "current_password": "...", "new_password": "8~64자, UTF-8 72바이트 이하" }
```

- 새 비밀번호 규칙은 가입과 같아요 (§2.1.1). 아니면 400 `INVALID_REQUEST`예요.
- 새 비밀번호가 지금 비밀번호와 같으면 400 `INVALID_REQUEST`예요 (이메일과 같은 규칙).
- 성공하면 **이 요청의 세션만 남기고** 그 사용자의 다른 세션을 모두 지워요 (다른 기기 로그아웃). 지금 기기는 로그인이 유지돼요. 세션은 비밀번호 변경이 커밋된 뒤에 지워요.

공통 실패:

- 소셜 계정이면 403 `AUTH_NOT_EMAIL_ACCOUNT`.
- 지금 비밀번호가 틀리면 400 `AUTH_WRONG_PASSWORD`. 401이면 앱이 세션 만료로 보고 로그아웃시켜서 400을 써요.
- 확인 순서는 계정 종류(403) → 계정 잠금(429) → 지금 비밀번호(400) → 지금 값과 같은지(400)·이메일 중복(409)이에요. 형식 오류(400 `INVALID_REQUEST`)는 그 전에 걸러요.
- 사용자 행을 잠가서(`SELECT ... FOR UPDATE`) 읽어요. 같은 사용자의 변경이나 탈퇴가 동시에 와도 하나씩 처리해서 서로 덮어쓰지 않아요. 앞에서 탈퇴했으면 401 `UNAUTHORIZED`예요.
- 로그인과 같은 요청 횟수 제한을 받아요 (§2). 넘으면 429 `RATE_LIMITED`.
- 계정마다 지금 비밀번호를 틀린 횟수를 세요 (#315). IP를 바꿔 가며 대입해도 막으려고요.
  - 처음 틀린 때부터 **15분 안에 5번** 틀리면 그 계정을 **15분** 잠가요. 다섯 번째까지는 400 `AUTH_WRONG_PASSWORD`이고, 그 뒤 요청부터 429 `RATE_LIMITED` + `Retry-After`(남은 초)예요.
  - 이메일 변경과 비밀번호 변경의 틀린 횟수를 합쳐서 세요. 어느 IP·기기에서 보내도 같은 계정이면 같이 세요.
  - **잠금 중에는 맞는 비밀번호도 429예요.** 비밀번호를 확인하지 않아서 잠금 중에 대입한 비밀번호가 맞았는지 알 수 없어요.
  - 트레이드오프: 세션을 가진 다른 사람이 일부러 틀려서 주인의 이메일·비밀번호 변경을 15분씩 계속 막을 수 있어요. 그동안 주인은 로그인·로그아웃과 탈퇴는 그대로 할 수 있지만, 비밀번호를 바꿔 다른 기기의 세션을 끊는 건 잠금이 풀린 뒤에만 돼요.
  - 맞는 비밀번호로 확인을 통과하면 틀린 횟수를 0으로 되돌려요. 잠금이 풀리거나 15분이 지나도 0부터 다시 세요.
  - 기록은 서버 메모리에만 둬요 (서버 1대). 서버를 다시 켜면 지워져요. 로그인(`POST /auth/login`)에는 적용하지 않아요.
  - 한도와 시간은 서버 설정(`kkulevel.rate-limit.password-*`)으로 바꿀 수 있어요.

### 2.3 온보딩

`GET /onboarding/outfits` 응답 `200`:

```json
{
  "items": [ { "id": 1, "image_url": "/onboarding/outfits/1/image", "tags": ["셔츠", "슬랙스"], "display_order": 1 } ],
  "level_labels": [ { "level": 1, "label": "집 앞 편의점" } ]
}
```

- 모든 사용자에게 같은 세트를 `display_order` 순서로 보여 줘요.
- `image_url`은 서버 base URL 뒤에 붙이는 경로예요. 이미지도 `Authorization` 헤더가 필요해요.
- `level_labels`: 02 화면의 레벨(1~5) 구간 문구 (§8 Q9).
- 기준 레벨은 넣지 않아요. 평가가 기준 쪽으로 쏠리지 않게 하려는 거예요.

`PUT /onboarding/ratings` 요청:

```json
{ "ratings": [ { "outfit_id": 1, "score": 3 }, { "outfit_id": 2, "score": 5 } ] }
```

- 모든 기준 착장을 한 번씩, 점수는 1~5 정수예요. 빠지거나 중복이거나 없는 `outfit_id`면 400 `INVALID_REQUEST`예요. 없는 `outfit_id`면 `message`에 그 id를 적어요.
- 기존 평가 삭제·저장과 `scale` 학습을 **한 트랜잭션**으로 처리해요. 학습이 안 되면 422 `SCALE_NOT_FITTABLE`을 주고 롤백해서, 기존 평가와 스케일을 그대로 둬요 (§8 Q8).
  - 학습이 안 되는 경우는 점수가 전부 같거나, 기준 레벨과 거꾸로 매겨서 기울기 `a`가 0.3보다 작을 때예요 (#20, #55). 기준과 상관없이 흩어진 점수는 학습돼요.
- 같은 사용자가 동시에 두 번 보내도(버튼을 두 번 누른 경우) 하나씩 처리해서 모두 `200`이에요. 나중에 처리한 점수가 남아요.
- 성공하면 `200 { "mean_offset": -1.5 }` (평균(내 점수 − 기준 레벨), 02-9 요약). 같은 요청을 다시 보내도 결과가 같아요 (멱등).
- 08-A [기준 레벨 다시 매기기]도 이 API로 덮어써요.

`GET /onboarding/level-outfits` 응답 `200` (정책서 P-4, #161):

```json
{
  "items": [
    { "level": 1, "image_url": "/onboarding/outfits/8/image" },
    { "level": 2, "image_url": "/onboarding/outfits/8/image" },
    { "level": 3, "image_url": "/onboarding/outfits/11/image" },
    { "level": 4, "image_url": "/onboarding/outfits/3/image" },
    { "level": 5, "image_url": "/onboarding/outfits/14/image" }
  ]
}
```

- 05·06에서 그 레벨의 내 사진이 없을 때 대신 보여 줄 착장이에요. 레벨 1~5마다 하나씩 줘요.
- 내가 그 점수를 준 착장 중 `display_order`가 가장 앞인 것이에요. 그 점수를 준 착장이 없으면 점수 차이가 가장 작은 착장이고, 차이가 같으면 낮은 점수 쪽이에요. 그래서 같은 착장이 여러 레벨에 나올 수 있어요.
- 내가 준 점수만 쓰고 기준 레벨은 보지 않아서, 응답으로 기준 레벨을 알 수 없어요.
- 평가하지 않았으면 빈 `items`예요. 다시 매기면(08-A) 새 점수로 골라요.
- 이미지는 `GET /onboarding/outfits/{id}/image`를 그대로 써요.

## 3. 우리 서비스 토큰 (세션)

| 항목 | 값 |
|---|---|
| 형식 | 불투명 문자열(세션 ID). 앱은 내용을 해석하지 않아요 |
| 전달 | 요청: `Authorization: Bearer <access_token>` · 응답: 로그인 응답 바디의 `access_token`. 쿠키는 쓰지 않아요 |
| 서버 저장 | Spring Session JDBC (`spring_session` 테이블) |
| 수명 | 14일 동안 쓰지 않으면 만료(쓸 때마다 연장). 계속 써도 로그인한 지 30일이 지나면 만료 |
| 갱신 | 없어요. 만료·로그아웃·탈퇴 뒤에는 401 → 다시 로그인 |
| 발급 | 로그인할 때마다 새 세션을 만들어요. 기기마다 세션이 따로 있어요 |
| 폐기 | 로그아웃은 현재 세션, 탈퇴는 그 사용자의 모든 세션, 비밀번호 변경은 그 요청의 세션을 뺀 모든 세션. **바로 반영돼요** |

- **트레이드오프:** 세션 ID가 DB에 평문으로 저장돼요. DB가 유출되면 세션을 탈취할 수 있어요.
- 대신 JWT의 "서명 키가 새면 모든 사용자 위조" 위험과 `JWT_SECRET` 관리가 없어요.

## 4. 앱(Android) 가이드

1. 카카오(Kakao SDK)·구글(Credential Manager) SDK로 ID Token을 받아요. `SecureRandom`으로 만든 nonce를 SDK와 서버에 같이 넘겨요 (§8 Q3, [`android-app/docs/social-login.md`](../android-app/docs/social-login.md)).
2. `POST /auth/oauth/{provider}` 응답의 `access_token`을 기기에 암호화해서 저장해요 (`SessionStore.install`, `EncryptedTokenPersistence`).
3. 이동: `is_new`면 01-C 닉네임 설정, `onboarded == false`면 02-0, 그 외는 03 홈. 백스택을 비우고 이동해요.
4. 401은 네트워크 계층(`SessionInterceptor`)이 토큰을 지우고 01-A로 보내요. 화면에서 따로 처리하지 않아도 돼요.
5. 로그아웃(`SessionRepository.logout`): `POST /auth/logout`을 호출하고, 성공 여부와 상관없이 저장한 토큰을 지운 뒤 로그인 화면으로 이동해요(백스택 비우기).
6. 앱에 넣는 값은 공개 키뿐이에요 (카카오 네이티브 앱 키, 구글 client id). secret은 넣지 않아요.
7. 토큰과 ID Token을 로그에 남기지 않아요. OkHttp `HttpLoggingInterceptor`를 켤 때는 헤더 출력을 꺼요.
8. 에러 분기는 응답의 `error.code`로 해요. `message`는 개발자용이라 화면에 그대로 보여 주지 않아요.

## 5. 에러

PLAN §5 형식을 따라요.

```json
{ "error": { "code": "AUTH_ID_TOKEN_INVALID", "message": "id token verification failed" } }
```

- `code`: 앱이 분기에 쓰는 고정 문자열이에요. 바꾸면 Breaking이에요.
- `message`: 개발자용이에요 ([`android-app/docs/conventions.md`](../android-app/docs/conventions.md)). 검증 실패의 세부 원인이나 예외 메시지는 넣지 않아요.

| HTTP | code | 언제 |
|---|---|---|
| 400 | `INVALID_REQUEST` | 필드 누락, 형식·범위 오류 |
| 400 | `AUTH_PROVIDER_UNSUPPORTED` | `kakao`, `google` 외의 provider |
| 400 | `AUTH_WRONG_PASSWORD` | 이메일·비밀번호 변경에서 지금 비밀번호가 틀림 (로그인한 상태라 401을 쓰지 않아요) |
| 401 | `AUTH_ID_TOKEN_INVALID` | ID Token 검증 실패 (서명, iss, aud, 만료, nonce. 원인은 구분하지 않아요) |
| 401 | `AUTH_INVALID_CREDENTIALS` | 이메일 또는 비밀번호가 틀림 (어느 쪽인지 구분하지 않아요) |
| 401 | `UNAUTHORIZED` | 토큰 없음, 형식이 틀림, 없는·만료된·로그아웃·탈퇴로 폐기된 세션 (구분하지 않아요) |
| 403 | `FORBIDDEN` | 권한 없음 |
| 403 | `AUTH_NOT_EMAIL_ACCOUNT` | 소셜 계정이 이메일·비밀번호를 바꾸려 함 |
| 409 | `AUTH_EMAIL_TAKEN` | 이미 가입된 이메일 (이메일 가입, 이메일 변경) |
| 422 | `SCALE_NOT_FITTABLE` | 온보딩 점수로 스케일을 만들 수 없음 → 재평가 요청 |
| 429 | `RATE_LIMITED` | 요청이 너무 많음. `Retry-After` 헤더 포함 |
| 500 | `INTERNAL_ERROR` | 서버 오류 (내부 정보는 넣지 않아요) |
| 503 | `AUTH_PROVIDER_UNAVAILABLE` | 서버에 그 제공자 설정(client id)이 없거나 공개키(JWKS)를 가져오지 못함 |

목록은 `{"items": [...]}` 형식이에요 (PLAN §5). auth API에는 아직 페이지네이션이 필요 없어요.

## 6. 데이터 소유권

| 테이블 | 쓰기 | 읽기 | 비고 |
|---|---|---|---|
| `users` | auth | 전원 (§1.1 조회 메서드 권장) | 아래 변경 제안 |
| `onboarding_ratings` | auth | scale | UQ(user_id, outfit_id), 재평가하면 덮어써요 |
| `spring_session`, `spring_session_attributes` | auth (Spring Session) | — | 다른 패키지는 직접 읽지 않아요 |
| `reference_outfits`, `level_labels` | 시드 (이종원) | onboarding | |

**`users`** (`V12__create_users.sql`, #109):

- 소셜 계정은 UQ(`login_type`, `provider_sub`)로 찾아요. **이메일로 계정을 합치지 않아요.**
- 이메일 중복은 이메일 가입(`login_type = 'email'`)끼리만 막아요 (부분 유니크 인덱스). 소셜 계정에는 이메일을 저장하지 않아요.
- `email`, `password_hash`, `provider_sub`는 nullable. `id`는 `bigint` (§8 Q6).

## 7. ID Token 검증 기준 (서버)

| 항목 | 카카오 | 구글 |
|---|---|---|
| JWKS | `https://kauth.kakao.com/.well-known/jwks.json` | `https://www.googleapis.com/oauth2/v3/certs` |
| `iss` | `https://kauth.kakao.com` | `https://accounts.google.com` 또는 `accounts.google.com` |
| `aud` | 카카오 네이티브 앱 키 (서버 env `KAKAO_CLIENT_IDS`) | `serverClientId` = 웹 클라이언트 ID (서버 env `GOOGLE_CLIENT_IDS`) |
| 공통 | 서명 RS256 고정, `exp`, `sub`, `nonce`, 시계 오차 30초 | 같음 |

- 구현은 제공자별 `NimbusJwtDecoder.withJwkSetUri(...)` + `JwtValidators`예요. ID Token 파서를 직접 만들지 않아요.
- 카카오는 콘솔에서 OpenID Connect를 켜야 ID Token이 나와요.
- JWKS 조회는 연결 3초·읽기 5초 타임아웃이에요. 서버 env의 client id가 비어 있으면 그 제공자 로그인은 503이에요.

## 8. Open Questions

| # | 질문 | 같이 정할 사람 | 제안 |
|---|---|---|---|
| Q1 | ~~이메일 로그인을 완전히 뺄지~~ | 전원 | **정리됨:** 이메일·소셜 모두 지원 (손의권 13bc0f1). §2.1.1 |
| Q2 | ~~우리 서비스 토큰: 세션 vs JWT~~ | 전원 | **정리됨:** 세션 (팀 논의 2026-11-18, #78·#79). 로그아웃·탈퇴를 바로 반영할 수 있고 서명 키 관리가 없어요 |
| Q3 | nonce를 누가 만들고 재사용을 어떻게 막을지 | 김준엽 | **지금:** 앱이 `Random.secure()`로 만들고 서버는 ID Token의 `nonce`와 같은지만 봐요. 탈취한 ID Token을 nonce와 같이 다시 보내는 건 못 막아요 (ID Token 만료 전까지). **나중에(확장):** 서버가 1회용 nonce를 발급(짧은 TTL, 쓰면 삭제) |
| Q4 | ~~탈퇴한 소셜 계정으로 다시 로그인하면?~~ | 전원 | **정리됨:** 탈퇴할 때 `provider_sub`·이메일을 지워서 UQ 충돌이 없고, 다시 로그인하면 새 계정 |
| Q5 | ~~약관 동의 기록을 어디에 둘지~~ | 이종원 | **정리됨:** `users.terms_agreed_at`. 이메일 가입은 가입 때, 소셜은 01-C `PATCH /users/me`의 `terms_agreed` |
| Q6 | ~~`users.id` 타입~~ | 이종원 | **정리됨:** `bigint` |
| Q7 | ~~`is_new` 다음 화면(닉네임·약관)이 Figma와 `AppRoute`에 없어요~~ | 손의권 · 김준엽 | **정리됨:** Figma에 01-C 닉네임 설정이 생겨서 `AppRoute.nickname`(`/login/nickname`)으로 추가했어요. 01-B는 이메일 회원가입으로 남겨요 (Q1) |
| Q8 | ~~평가 저장과 스케일 학습을 한 트랜잭션으로 묶을지~~ | 이종원 | **정리됨:** 묶어요. 학습이 안 되면 롤백 (#110) |
| Q9 | ~~02 화면의 레벨 구간 문구를 앱에 어떻게 줄지~~ | 이종원 · 손의권 | **정리됨:** `GET /onboarding/outfits` 응답의 `level_labels` (#110) |
| Q10 | ~~02-9 요약값을 어디서 받을지~~ | 이종원 · 김준엽 | **정리됨:** `PUT /onboarding/ratings` 응답 `200 { "mean_offset": -1.5 }` (#110). 기준 레벨 하나하나는 주지 않아요 |

**v0.1 질문 중 B안으로 정리된 것**

- a·b 계산 위치 → `scale` 패키지. auth는 평가를 저장한 뒤 메서드를 호출해요.
- 마이그레이션 도구 → Flyway (`server/src/main/resources/db/migration`)
- DB 위치·배포 → GCP VM 1대의 docker compose 안 Postgres
- FCM 기기 토큰 → `notify` 패키지 (손의권)
- 친구 기능 → 확장 범위
- 탈퇴한 이메일 재가입 → 새 계정 (Q4). 이메일 소유 인증 → MVP에서 하지 않아요

---

## Changelog

| 버전 | 날짜 | 변경 | 영향 |
|---|---|---|---|
| v0.1 | 2026-11-10 | 초안 (Go 서비스, RS256 JWT, Redis refresh) | 전원 |
| v0.2 | 2026-11-17 | B안 모놀리스 반영: 소셜 로그인 + 세션 기본안, `/v1` 제거, refresh·JWKS·친구 API 제거, 에러 코드 교체, Open Questions 다시 작성 | 전원 (Breaking) |
| v0.2.1 | 2026-11-17 | 01-C 화면 반영(Q7 정리), 닉네임 2~10자, Q10(02-9 요약값) 추가 | 이종원 · 손의권 |
| v0.3 | 2026-11-28 | 구현 기준으로 정리: 세션 확정, 이메일 가입·로그인 추가, `terms_agreed`, `level_labels`, `mean_offset`, 에러 코드를 서버 `ErrorCode`와 맞춤(`INVALID_REQUEST`, `UNAUTHORIZED`), 로그인 요청 횟수 제한, Q1·Q2·Q4~Q6·Q8~Q10 정리 | 전원 |
| v0.3.1 | 2026-12-01 | 동시 첫 소셜 로그인도 모두 `200`(#140), 가입 비밀번호 UTF-8 72바이트 제한, 가입 닉네임도 앞뒤 공백을 지운 뒤 2~10자 (#109 리뷰) | 앱 01-A·01-B |
| v0.3.2 | 2026-12-04 | `GET /onboarding/level-outfits` 추가 (정책서 P-4, #161) | 앱 05·06 |
| v0.3.3 | 2026-12-13 | 내 정보에 `email` 추가, `PUT /users/me/email`·`PUT /users/me/password` 추가, `AUTH_WRONG_PASSWORD`·`AUTH_NOT_EMAIL_ACCOUNT` 추가, 두 API에 로그인 요청 횟수 제한 적용, 요청 횟수 제한은 디코딩한 경로로 셈 (#299) | 앱 12 |
| v0.3.4 | 2026-12-13 | 이메일·비밀번호 변경에서 계정마다 지금 비밀번호를 15분 안에 5번 틀리면 15분 잠금(맞는 비밀번호도 429 `RATE_LIMITED`) (#315) | 앱 12 |
