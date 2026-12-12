# 서버 컨벤션 (Spring Boot) · 초안

`server/`에서 API를 만들 때 지킬 규칙이에요. 이 문서만 보고 자기 기능을 붙일 수 있게 썼어요.
기획은 [`plan/PLAN.md`](../../plan/PLAN.md), 앱 쪽 규칙은 [`android-app/docs/conventions.md`](../../android-app/docs/conventions.md)를 보세요.

> **초안이에요.** #6에서 서버를 Spring Boot 앱 하나로 만들기로 정한 뒤, 개발을 시작하기 전에 맞춰 둘 규칙을 먼저 적었어요.
> 이 문서에 나오는 공통 클래스(`ApiException`, `ErrorCode`, `@LoginUser`, `ItemsResponse`)는 #11의 뼈대에 있어요. 뼈대는 이종원이 만들었어요.
> 고칠 점이 있으면 PR 리뷰나 Issue로 의견 주세요.

> 기능 간 호출 계약과 구현 상태는 [`docs/internal-api.md`](../../docs/internal-api.md)에 정리해요. #20의 스케줄러·조회 조건 수정안은 2026-11-29 12:53:43 KST까지 추가 반대 의견이 없어 협업 규칙에 따라 확정으로 반영했어요.

## 0. 시작하기

| 항목 | 값 |
|---|---|
| 언어 | **Kotlin 2.3.21** |
| JDK | **21** (Gradle toolchain으로 고정) |
| 프레임워크 | **Spring Boot 4.1.2** (Web MVC, Validation, Security, Data JPA) |
| 빌드 | Gradle (Kotlin DSL), Gradle Wrapper 사용 |
| DB | PostgreSQL. 스키마 변경은 Flyway 마이그레이션으로 해요 |
| 테스트 | JUnit 5, MockMvc, Testcontainers(PostgreSQL) |
| 포트 | 8080 (앱의 `API_BASE_URL` 기본값과 같아요) |

버전은 뼈대를 만드는 시점의 Spring Initializr 기본값이에요. CI도 같은 버전을 써요. 버전을 올릴 때는 이 표도 같이 고쳐요.

로컬 실행과 테스트에 **Docker**가 필요해요. 로컬 PostgreSQL을 띄우고, 테스트가 Testcontainers로 DB를 띄우기 때문이에요.

### 뼈대 만들 때 (Spring Initializr)

[start.spring.io](https://start.spring.io)에서 아래처럼 고르면 필요한 플러그인과 설정이 자동으로 들어가요.

| 항목 | 값 |
|---|---|
| Project | Gradle - Kotlin |
| Language | Kotlin |
| Spring Boot | 4.1.2 |
| Group / Artifact | `com.kkulevel` / `server` |
| Java | 21 |
| Dependencies | Spring Web, Spring Data JPA, Validation, Spring Security, OAuth2 Resource Server, Flyway Migration, PostgreSQL Driver, Testcontainers, Spring Boot Actuator, Configuration Processor, SpringDoc OpenAPI |

Kotlin으로 Spring과 JPA를 쓰려면 아래 설정이 꼭 있어야 해요. Initializr가 넣어 주니 지우지 않아요.

- `kotlin("plugin.spring")`: `@Service`, `@Transactional` 등이 붙은 클래스를 자동으로 `open`으로 만들어요. 없으면 Spring이 프록시를 만들지 못해요.
- `kotlin("plugin.jpa")`: 엔티티에 JPA가 요구하는 기본 생성자를 만들어 줘요.
- `allOpen` 블록(`@Entity`, `@MappedSuperclass`, `@Embeddable`): 엔티티를 `open`으로 만들어 지연 로딩이 동작하게 해요.
- `-Xjsr305=strict`: Spring API의 null 가능 여부를 Kotlin 타입으로 엄격하게 검사해요.
- `jackson-module-kotlin`: Kotlin 클래스를 JSON으로 읽고 써요.

Initializr 결과에 더한 것:

- ktlint(`org.jlleitschuh.gradle.ktlint`)를 `./gradlew check`에 넣었어요. 자동으로 고치려면 `./gradlew ktlintFormat`을 써요.
- 의존성 버전은 `server/gradle.lockfile`로 고정해요. 의존성을 바꾸면 `./gradlew dependencies --write-locks`로 잠금 파일을 다시 만들어 같이 커밋해요.

### 실행과 검사

```sh
cd server
cp .env.example .env                           # 처음 한 번. 값을 채워요
docker compose -f compose.local.yml up -d      # 로컬 PostgreSQL
./gradlew bootRun     # 로컬 실행 (local 프로필, server/.env를 읽어요)
./gradlew check       # 린트 + 테스트. PR을 올리기 전에 통과해야 해요
```

DB는 각자 설치하지 않고 이 Compose 파일로만 띄워요. 테이블 보기, 처음부터 다시 만들기, 테스트·VM DB와의 관계는 [`database.md`](database.md)에 있어요.

앱↔서버 API 명세는 별도 수기 명세서 대신 **springdoc OpenAPI**로 관리해요 (#20 5번). 앱을 띄운 뒤 `http://localhost:8080/swagger-ui.html`에서 보고, OpenAPI JSON은 `/v3/api-docs`에서 확인해요. 기능 간 Service 호출 계약은 [`docs/internal-api.md`](../../docs/internal-api.md)에 적어요.

## 1. 패키지 구조

서버는 앱 하나지만 담당은 **기능 패키지**로 나눠요. 예전 계획의 "서비스"가 패키지가 된 거예요.
최상위를 기능(도메인)으로 나누고, 모든 기능 패키지 안은 똑같이 네 개의 하위 패키지로 나눠요.

```
server/src/main/kotlin/com/kkulevel/
├── KkulevelApplication.kt
├── common/                 # 모든 기능이 쓰는 기반
│   ├── config/             #   Security, OpenAPI, 환경 변수(KkulevelProperties)
│   ├── auth/               #   로그인 세션(발급·폐기, Bearer 헤더), @LoginUser
│   ├── dto/                #   ItemsResponse
│   ├── event/              #   기능 사이에 주고받는 이벤트 타입 (UserWithdrawnEvent)
│   └── error/              #   ApiException, ErrorCode, 전역 예외 처리
└── <기능>/
    ├── controller/         #   HTTP 요청·응답      <기능>Controller.kt
    ├── service/            #   비즈니스 로직, 트랜잭션  <기능>Service.kt
    ├── domain/             #   JPA 엔티티, Repository, enum
    └── dto/                #   요청·응답 DTO
```

예: `appointment`

```
appointment/
├── controller/
│   └── AppointmentController.kt
├── service/
│   └── AppointmentService.kt
├── domain/
│   ├── Appointment.kt
│   ├── AppointmentParticipant.kt
│   ├── AppointmentStatus.kt
│   ├── AppointmentRepository.kt
│   └── AppointmentParticipantRepository.kt
└── dto/
    ├── CreateAppointmentRequest.kt
    └── AppointmentResponse.kt
```

| 하위 패키지 | 들어가는 것 | 의존해도 되는 것 |
|---|---|---|
| `controller` | `@RestController` | 같은 기능의 `service`, `dto` |
| `service` | `@Service`. 다른 기능이 호출하는 공개 메서드와 이벤트 리스너도 여기 있어요 | 같은 기능의 `domain`, `dto`, 다른 기능의 `service`, `common`의 이벤트 타입 |
| `domain` | `@Entity`, Repository 인터페이스, enum, 계산 로직처럼 Spring 없이 도는 코드 | 아무것도 의존하지 않아요 (`common`만) |
| `dto` | 요청·응답 `data class` | 같은 기능의 `domain`의 enum |

- 파일이 한두 개뿐이어도 네 하위 패키지 구조를 지켜요. 기능마다 구조가 같아야 남의 코드를 찾기 쉬워요. 뼈대에 기능 7개의 네 하위 패키지를 모두 만들어 두었어요. 아직 파일이 없는 하위 패키지에는 git이 빈 폴더를 올리도록 `.gitkeep`만 있어요. 첫 파일을 넣을 때 `.gitkeep`은 지우고, 끝까지 쓰지 않는 하위 패키지(예: 외부 API가 없는 `scale`의 `controller/`)는 폴더째 지워요.
- `controller`가 `domain`의 Repository를 직접 부르지 않아요. 항상 `service`를 거쳐요.
- `domain`은 `service`, `controller`, `dto`를 import하지 않아요.

| 기능 패키지 | 맡는 것 | 쓰기 담당 테이블 (PLAN §6) | 담당 |
|---|---|---|---|
| `auth` | 가입, 로그인, 세션 발급·폐기, 내 정보 | `users`, `spring_session` | 김준엽 |
| `onboarding` | 기준 착장 조회, 평가 저장 | `reference_outfits`, `onboarding_ratings`, `level_labels` | 김준엽 |
| `appointment` | 약속 CRUD, 초대 코드, 레벨 입력, 결과 | `appointments`, `appointment_participants` | 최서준 |
| `scale` | 스케일 학습, 공통 레벨 계산, 피드백 보정 | `user_scales` | 이종원 |
| `feedback` | 약속 후 피드백 | `appointment_feedbacks` | 손의권 |
| `photo` | 레벨별 사진 | `level_photos` | 손의권 |
| `notify` | 푸시 토큰, 알림 발송·기록 | `device_tokens`, `notifications`, `notification_settings` | 손의권 |
| `friend` | 친구 코드, 친구 요청·수락·삭제·차단 (확장) | `friendships` | 이종원 |

규칙:

- **다른 기능의 `domain`(Repository와 엔티티)을 직접 쓰지 않아요.** 다른 기능의 데이터가 필요하면 그 기능의 `Service` 공개 메서드를 호출해요. 테이블마다 쓰는 곳이 한 군데여야 누가 바꿨는지 찾을 수 있어요.
- 예전 계획의 내부 API는 아래처럼 Service 호출로 바뀌었어요. 주고받는 필드는 [`docs/internal-api.md`](../../docs/internal-api.md)의 예시를 따라요.

  | 예전 내부 API | 이제 |
  |---|---|
  | `POST /internal/scales/{user_id}/fit` | `onboarding` → `ScaleService.fit(userId, pairs)` |
  | `POST /internal/common-level` | `appointment` → `ScaleService.computeCommonLevel(participants)` |
  | `POST /internal/notify` | `appointment` → `NotifyService.send(...)` |
  | `POST /internal/scales/{user_id}/feedback` | `feedback` → `ScaleService.applyFeedback(userId, appointmentId, answer)` |

- **`scale`과 `notify`는 다른 기능을 호출하지 않아요.** 호출이 한 방향이어야 순환 참조가 안 생겨요.
- 다른 기능이 알려 주는 일을 받을 때는 Spring 애플리케이션 이벤트를 써요. 이벤트 타입은 `common/event`에 두고, 받는 기능은 그 타입만 import해요. 발행한 기능의 패키지에는 의존하지 않아요. 예: 탈퇴하면 auth가 `UserWithdrawnEvent`를 발행하고 friend·notify·photo가 받아서 자기 행을 지워요 ([`internal-api.md`](../../docs/internal-api.md) §9).
- 다른 기능이 호출하는 Service 메서드의 시그니처를 바꿀 때는 호출하는 쪽 담당자를 리뷰어로 지정해요.
- `common/`을 바꾸면 모두에게 영향이 가요. 뼈대를 만든 이종원을 리뷰어로 넣어요.

## 2. 새 API 추가하기

`GET /appointments/{id}` (약속 상세)를 예로 들어요. 순서는 DTO → Controller → Service → 테스트예요.

### ① DTO · `appointment/dto/AppointmentResponse.kt`

엔티티를 그대로 응답으로 내보내지 않아요. 응답에 넣을 필드만 DTO에 적어요.

요청·응답 DTO와 필드에 `@Schema`로 의미를 설명해요. 범위·단위, null이 되는 조건, 비공개로 제외하는 값처럼 앱 담당자가 알아야 할 내용을 적어요. Kotlin 프로퍼티에는 `@field:Schema`를 사용해요. 예: `@field:Schema(description = "내 결과 레벨(1~5). 결과가 없으면 null")`. 검증은 기존 Validation 애너테이션으로 처리하고 문서 설명과 실제 동작을 함께 맞춰요.

```kotlin
data class AppointmentResponse(
    val id: Long,
    val title: String,
    val startsAt: OffsetDateTime,
    val status: AppointmentStatus,
    val mySelectedLevel: Int?,        // 내 값만 넣어요. 다른 참여자의 selected_level은 필드 자체가 없어요
    val submittedCount: Int,
    val participantCount: Int,
)
```

요청 DTO에는 검증 애너테이션을 붙여요.

```kotlin
data class SubmitLevelRequest(
    @field:Min(1) @field:Max(5)
    val level: Int,
)
```

### ② Controller · `appointment/controller/AppointmentController.kt`

Controller는 요청을 받아 Service에 넘기고 DTO를 돌려주기만 해요. 로직과 Repository 호출은 넣지 않아요.

각 엔드포인트 메서드에 `@Operation(summary = "...", description = "...")`을 붙여 목적과 동작 조건을 설명해요. 인증·권한, 상태에 따른 실패, 제출 후 상태 변화처럼 메서드 이름만으로 알 수 없는 조건도 적어요. API 동작이나 DTO를 바꾸면 같은 PR에서 `@Operation`·`@Schema`를 갱신하고 Swagger UI에 실제 필드·설명이 나오는지 확인해요.

```kotlin
@RestController
@RequestMapping("/appointments")
class AppointmentController(
    private val appointmentService: AppointmentService,
) {
    @GetMapping("/{id}")
    fun get(@LoginUser userId: Long, @PathVariable id: Long): AppointmentResponse =
        appointmentService.get(userId, id)

    @PostMapping("/{id}/level")
    fun submitLevel(
        @LoginUser userId: Long,
        @PathVariable id: Long,
        @Valid @RequestBody request: SubmitLevelRequest,
    ) = appointmentService.submitLevel(userId, id, request.level)
}
```

### ③ Service · `appointment/service/AppointmentService.kt`

```kotlin
@Service
@Transactional(readOnly = true)
class AppointmentService(
    private val appointmentRepository: AppointmentRepository,
    private val participantRepository: AppointmentParticipantRepository,
    private val scaleService: ScaleService,        // 다른 기능은 Service로만 불러요
) {
    fun get(userId: Long, id: Long): AppointmentResponse {
        val appointment = appointmentRepository.findByIdOrNull(id)
            ?: throw ApiException(ErrorCode.APPOINTMENT_NOT_FOUND)
        val me = participantRepository.findByAppointmentIdAndUserId(id, userId)
            ?: throw ApiException(ErrorCode.APPOINTMENT_FORBIDDEN)
        // ... DTO로 변환
    }

    @Transactional
    fun submitLevel(userId: Long, id: Long, level: Int) { /* ... */ }
}
```

- 클래스에 `@Transactional(readOnly = true)`를 걸고, 값을 바꾸는 메서드에만 `@Transactional`을 다시 붙여요.
- 권한 확인(이 약속의 참여자인지 등)은 Service에서 해요.
- 같은 트랜잭션에 참여한 Service가 런타임 예외를 던지면 호출자가 잡아도 rollback-only가 되어 커밋이 실패할 수 있어요. 결과 계산은 `ScaleService.hasScale`로 먼저 확인하고, 피드백의 `applyFeedback` 실패는 저장까지 함께 롤백해요 (internal-api §2·§4).
- 알림은 호출한 쪽의 트랜잭션 안에서 `NotifyService.send(userIds, appointmentId, content)`를 불러요 (#16·#19). `content`는 `NotificationContent`의 상황별 타입을 쓰고, 문구·화면 매핑은 notify가 정해요.
- notify는 같은 트랜잭션에서 `notifications`를 저장하고 `TransactionSynchronization.afterCommit`에서 FCM을 동기로 보내요. 롤백되면 기록과 푸시 모두 남지 않아요. 외부 트랜잭션이 없으면 `send`가 자체 트랜잭션을 열고 커밋 직후 발송해요.
- FCM 발송 실패는 notify가 잡아 로그로 남기고 호출자에게 전파하지 않아요. 알림 기록의 DB 저장 실패는 전파될 수 있어요. `send`는 `Unit`을 반환하며 커밋 후 발송 결과를 반환하지 않아요.
- 피드백 저장과 `ScaleService.applyFeedback`은 한 트랜잭션으로 묶어요 (#18). 중복은 feedback의 `UQ(appointment_id, user_id)`로 막고 `FEEDBACK_ALREADY_SUBMITTED`(409)를 반환해요. 보정이 실패하면 저장도 롤백해요.

### ④ 테스트

[8. 테스트](#8-테스트)를 보세요. 새 API에는 성공 한 가지와 대표 실패 한 가지의 테스트를 같이 올려요.

## 3. API 규칙

PLAN §5의 공통 규칙을 서버에서는 이렇게 지켜요. 앱의 `ApiClient`가 이 형식을 전제로 만들어져 있어요.

| 규칙 | 서버에서 |
|---|---|
| JSON 필드는 `snake_case` | Jackson 전역 설정(`spring.jackson.property-naming-strategy: SNAKE_CASE`)으로 처리해요. Kotlin 필드는 `camelCase`로 쓰고 `@JsonProperty`는 붙이지 않아요 |
| 시각은 ISO 8601, `+09:00` | DTO에서는 `OffsetDateTime`을 쓰고, 공통 설정에서 시간대를 `Asia/Seoul`로 맞춰요 |
| 인증 헤더 | `Authorization: Bearer <access_token>` |
| 목록 응답 | `{"items": [...]}`. 공통 `ItemsResponse<T>`로 감싸요. 배열을 그대로 내보내지 않아요 |
| 헬스 체크 | `GET /actuator/health` (인증 없음). actuator는 `health`만 열어요 |
| enum 값 | 소문자 `snake_case` 문자열 (`collecting`, `resulted`, `more`). PLAN §6의 값과 같게 해요 |

경로:

- PLAN §5의 경로를 그대로 써요: `/auth`, `/users`, `/onboarding`, `/appointments`, `/scale`, `/photos`, `/feedback`, `/devices`, `/notifications`, `/friends`. `/api` 같은 prefix는 붙이지 않아요.
- 자원은 복수 명사, 단어 사이는 하이픈으로 써요. 예: `/appointments/{id}/participants`
- 로그인한 사용자 자신은 `/users/me`처럼 `me`로 표현해요. 경로에 `user_id`를 받지 않아요.

상태 코드:

| 상태 | 언제 |
|---|---|
| 200 | 성공 (조회, 수정) |
| 201 | 새로 만들었을 때 |
| 204 | 성공했고 돌려줄 내용이 없을 때 (삭제) |
| 400 | 형식 오류 (필드 누락, 범위 밖 값) |
| 401 | 토큰이 없거나 만료됨 |
| 403 | 로그인은 했지만 권한이 없음 (내가 참여하지 않은 약속 등) |
| 404 | 대상 없음 |
| 409 | 상태 충돌 (이미 제출함, 사진 칸이 가득 참 등) |
| 422 | 형식은 맞지만 처리할 수 없음 (스케일 학습 불가 등) |

API를 추가하거나 바꾸면 앱 담당자가 알 수 있게 PR 설명에 요청·응답 예시를 적어요. API 문서(OpenAPI)는 코드에서 자동으로 만들어요.

API 문서의 DTO 필드도 실제 JSON과 같은 `snake_case`예요. 현재 springdoc 3.2.0의 swagger-core는 문서 생성에 Jackson 2를 쓰고, 실제 응답은 Spring Boot의 Jackson 3를 써요.
`OpenApiConfig.snakeCaseModelResolver`는 Swagger mapper의 **복사본**에 `SNAKE_CASE`와 Jackson 2 Kotlin 모듈을 적용해요. Kotlin 모듈은 `isMe` 같은 Boolean 필드가 실제 JSON과 같은 `is_me`로 문서화되게 해요.
필드 이름 정책을 바꾸면 `application.yml`의 `spring.jackson.property-naming-strategy`와 이 resolver를 함께 수정해요. DTO마다 문서 전용 `@JsonNaming`을 붙이거나 전역 Swagger mapper를 직접 바꾸지 않아요.

## 4. 에러 처리

모든 에러 응답은 한 가지 형식이에요.

```json
{ "error": { "code": "APPOINTMENT_NOT_FOUND", "message": "appointment 12 not found" } }
```

- 에러를 낼 때는 `throw ApiException(ErrorCode.XXX)`만 써요. Controller에서 `ResponseEntity`로 에러를 직접 만들지 않아요.
- 에러 코드는 `common/error/ErrorCode.kt` enum 한 곳에 모아요. 코드마다 HTTP 상태와 기본 메시지를 같이 적어요.

  ```kotlin
  enum class ErrorCode(val status: HttpStatus, val defaultMessage: String) {
      // 공통 (뼈대에 있어요)
      INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid request"),
      UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "authentication required"),
      // 기능별로 추가하는 예
      APPOINTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "appointment not found"),
      PHOTO_SLOT_FULL(HttpStatus.CONFLICT, "photo slot is full"),
  }
  ```

  뼈대에 있는 공통 코드는 `INVALID_REQUEST`(400), `UNAUTHORIZED`(401), `FORBIDDEN`(403), `NOT_FOUND`(404), `METHOD_NOT_ALLOWED`(405), `INTERNAL_ERROR`(500)예요.
- `ApiException(ErrorCode.XXX)`처럼 메시지를 빼면 `defaultMessage`가 나가요. 상황을 더 적고 싶으면 `ApiException(ErrorCode.APPOINTMENT_NOT_FOUND, "appointment $id not found")`처럼 넘겨요.
- 코드 이름은 `<대상>_<상태>` 형태의 `UPPER_SNAKE_CASE`예요. 앱이 이 코드로 분기하니까 **한번 내보낸 코드는 이름을 바꾸지 않아요.**
- `message`는 개발자용이에요. 앱은 사용자에게 그대로 보여 주지 않으니 영어로 짧게 써도 돼요. 비밀번호, 토큰, 다른 사용자의 정보는 넣지 않아요.
- 검증 실패(`@Valid`)와 인증 실패(401), 예상하지 못한 예외(500)도 전역 예외 처리에서 같은 형식으로 바꿔요. 500 응답에는 스택 트레이스를 넣지 않아요.

## 5. 인증과 권한

- 이메일 로그인(`/auth/login`)·회원가입(`/auth/signup`), 소셜 로그인(`/auth/oauth/**`), `/actuator/health`, Swagger 경로(`/swagger-ui/**`, `/v3/api-docs/**`)를 뺀 모든 API는 토큰이 필요해요. 새 API는 기본적으로 인증이 걸려요. 로그아웃처럼 로그인한 사람이 부르는 `/auth` API도 인증이 필요해요.
- 토큰은 **서버 세션 ID**예요 (Spring Session JDBC, `spring_session` 테이블). 앱은 로그인 응답의 `access_token`을 `Authorization: Bearer <access_token>`으로 보내요. 쿠키는 쓰지 않아요.
- 세션은 `auth` 기능만 만들고 지워요. `common/auth/SessionTokenService`의 `issue(userId)`(로그인), `revoke(sessionId)`(로그아웃), `revokeAll(userId)`(탈퇴), `revokeOthers(userId, keepSessionId)`(비밀번호 변경)를 써요. 로그인할 때마다 새 세션을 만들어요.
- 세션은 14일 동안 쓰지 않거나(`spring.session.timeout`), 로그인한 지 30일이 지나면(`kkulevel.session.absolute-timeout`) 끝나요.
- 토큰이 없거나, 없는·만료된·폐기된 세션이거나, 헤더 형식이 틀리면 401(`UNAUTHORIZED`)이에요.
- 로그인한 사용자는 Controller 파라미터 `@LoginUser userId: Long`으로 받아요. **요청 본문이나 쿼리로 받은 `user_id`를 믿지 않아요.**
- "내 것인지", "이 약속의 참여자인지"는 Service에서 확인하고, 아니면 403을 내요.
  - 남의 것이 있는지조차 알려 주지 않아야 하면 403 대신 404를 내요 (예: 남의 알림을 읽음 처리하면 `NOTIFICATION_NOT_FOUND`).
- **다른 참여자의 `selected_level`은 어떤 응답에도 넣지 않아요** (PLAN §3). 화면에서 숨기는 걸로는 부족해서 응답 DTO에 필드를 두지 않는 방식으로 막아요. 참여자 목록 DTO에는 레벨 대신 제출 여부(`submitted`)와 닉네임(`nickname`)만 넣어요 (#162).
- 비밀번호는 해시로만 저장하고, 로그와 응답에 남기지 않아요.

## 6. DB와 JPA

### 엔티티 작성 규칙 (Kotlin)

```kotlin
@Entity
@Table(name = "level_photos")
class LevelPhoto(
    @Column(nullable = false)
    val userId: Long,

    @Column(nullable = false)
    var level: Int,

    @Column(nullable = false)
    var slot: Int,

    @Column(nullable = false)
    var imagePath: String,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
```

- **엔티티는 `data class`로 만들지 않아요.** 자동으로 생기는 `equals`, `hashCode`, `toString`이 지연 로딩과 충돌해요. 일반 `class`로 써요. DTO는 `data class`로 써요.
- `id`는 `val id: Long = 0`으로 둬요. nullable로 두면 쓰는 곳마다 `!!`가 필요해져요. 저장 전에는 0이에요.
- 바뀌지 않는 값은 `val`, 바뀌는 값은 `var`로 써요. 값을 바꿀 때는 밖에서 필드를 직접 고치기보다 엔티티에 의미가 드러나는 메서드(`moveTo(level, slot)`)를 둬요.
- null이 될 수 있는 컬럼만 nullable 타입(`String?`)으로 써요. DB의 `NOT NULL`과 Kotlin 타입을 맞춰요.
- Repository 조회는 `findByIdOrNull(id)`를 써요. `Optional`을 쓰지 않아요.

### 스키마와 테이블

- 테이블과 컬럼 이름은 PLAN §6을 따라요. 테이블은 복수 `snake_case`(`appointment_participants`), 엔티티 클래스는 단수 `PascalCase`(`AppointmentParticipant`)예요.
- **스키마는 Flyway 마이그레이션으로만 바꿔요.** `spring.jpa.hibernate.ddl-auto`는 `validate`로 두고, 엔티티만 고쳐서 테이블이 바뀌게 하지 않아요.
  - 위치: `server/src/main/resources/db/migration/`
  - 파일 이름: `V<번호>__<설명>.sql` (예: `V3__add_level_photos.sql`)
  - 이미 병합된 마이그레이션 파일은 고치지 않아요. 바꿀 게 있으면 새 번호로 추가해요.
  - 마이그레이션을 추가하는 PR은 이종원을 리뷰어로 지정해요. 번호가 겹치지 않게 PR을 올리기 전에 병합 대상 브랜치의 최신 상태를 받아요.
- 시드 데이터(`reference_outfits`, `level_labels`)도 마이그레이션으로 넣어요.
- 다른 기능의 엔티티와는 연관 관계(`@ManyToOne` 등)를 맺지 않고 `userId: Long`처럼 id만 가져요. 같은 기능 안에서는 연관 관계를 써도 되고, 기본은 `LAZY`예요.
- 레벨과 점수(1~5)는 DB `CHECK` 제약과 DTO 검증을 둘 다 걸어요.
- 시각 컬럼은 `timestamptz`, Kotlin 타입은 `OffsetDateTime`이에요.
- 조회 조건이 복잡해지면 Repository에 `@Query`로 적어요. Service에서 전체를 읽어 와 걸러내지 않아요.

## 7. 설정과 비밀값

- 설정은 `application.yml`에 두고, 환경마다 다른 값과 비밀값은 환경 변수로 받아요.
- 프로필은 `local`(내 PC)과 `prod`(VM) 두 개예요. 아무것도 지정하지 않으면 `local`이고, `local`은 `server/.env`를 읽어요. VM에서는 `SPRING_PROFILES_ACTIVE=prod`로 켜고 환경 변수를 실행 환경에서 넣어요.
- `.env`와 키 파일은 repo에 올리지 않아요. 필요한 환경 변수는 `server/.env.example`에 이름과 예시 값만 적어요.

| 환경 변수 | 용도 |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL 접속 (로그인 세션도 여기에 저장해요) |
| `FCM_CREDENTIALS_PATH` | Firebase 서비스 계정 키 파일 위치 |
| `PHOTO_DIR` | 사진 저장 폴더 |
| `PHOTO_CLEANUP_ENABLED` | 탈퇴한 사용자의 사진 폴더 정리. 기본 `true`, 끄려면 `false` |

코드에서 환경 변수를 직접 읽지 않고 `@ConfigurationProperties` 클래스(`common/config/KkulevelProperties.kt`)로 받아요. 값이 비어 있으면 앱이 뜨지 않아요. 새 환경 변수가 생기면 이 클래스, `application.yml`, `.env.example`, 위 표를 같이 고쳐요.

### 실행과 배포

- **VM:** `infra/docker-compose.yml`로 컨테이너 세 개(Caddy, Spring Boot 앱, PostgreSQL)를 띄워요. DB 데이터와 사진 폴더는 볼륨에 둬서 컨테이너를 다시 만들어도 남게 해요. 처음 설정은 [`infra/README.md`](../../infra/README.md)를 봐요.
- **빌드:** jar는 GitHub Actions에서 `./gradlew bootJar`로 만들어 VM으로 보내요. VM에서는 Gradle 빌드를 돌리지 않아요.
- **이미지:** `server/Dockerfile`은 JRE 21 이미지에 jar만 올리고, root가 아닌 사용자로 실행해요.
- **로컬:** `server/compose.local.yml`로 PostgreSQL만 띄우고 앱은 `./gradlew bootRun`으로 실행해요. VM과 같은 PostgreSQL 이미지예요 ([`database.md`](database.md)).
- PostgreSQL 포트는 VM 밖으로 열지 않아요.
- Compose 파일, `Dockerfile`, 배포 워크플로(`deploy.yml`)는 김준엽이 관리해요. 이 파일들을 바꾸는 PR은 김준엽을 리뷰어로 지정해요.

## 8. 테스트

| 대상 | 방식 |
|---|---|
| 계산 로직 (스케일 학습, 공통 레벨, 보정) | Spring 없이 순수 단위 테스트. PLAN §10의 "기준이 다른 가짜 사용자" 검증을 여기서 해요 |
| Service | 다른 기능의 Service는 가짜로 바꾸고 테스트 |
| API | `@SpringBootTest` + MockMvc로 요청부터 응답 JSON까지 확인. DB는 Testcontainers로 띄운 PostgreSQL |

- 테스트 클래스는 `<대상>Test`, 메서드 이름은 한국어 문장으로 써요.

  ```kotlin
  @Test
  fun `전부 같은 점수를 주면 스케일 학습에 실패한다`() { /* ... */ }
  ```

- API 테스트의 DB는 H2가 아니라 **실제 PostgreSQL**(Testcontainers)을 써요. `CHECK` 제약, `timestamptz`, Flyway 마이그레이션이 VM과 똑같이 동작해야 해서예요. 컨테이너 설정은 뼈대의 공통 테스트 설정 하나에 두고, 테스트마다 따로 띄우지 않아요.
- API 테스트 클래스에는 `@IntegrationTest`(`src/test/kotlin/com/kkulevel/support/`)만 붙여요. 앱, MockMvc, PostgreSQL 컨테이너를 모든 테스트가 같이 써요. 인증이 필요한 API는 `TestTokens.bearer(userId)`로 토큰을 만들어 `Authorization` 헤더에 넣어요. 실제 로그인과 같은 방식으로 그 사용자의 세션을 만들어 줘요.

  ```kotlin
  @IntegrationTest
  class AppointmentControllerTest(@Autowired private val mockMvc: MockMvc) {
      @Test
      fun `없는 약속을 조회하면 404를 돌려준다`() {
          mockMvc.get("/appointments/999") {
              header("Authorization", TestTokens.bearer(userId = 1))
          }.andExpect {
              status { isNotFound() }
              jsonPath("$.error.code") { value("APPOINTMENT_NOT_FOUND") }
          }
      }
  }
  ```
- API 테스트에서는 응답 필드가 `snake_case`인지, 에러 `code`가 맞는지 확인해요.
- "다른 참여자의 `selected_level`이 응답에 없다"는 테스트는 꼭 넣어요 (PLAN §10).
- CI는 `server/**`가 바뀐 PR마다 `./gradlew check`를 돌려요.

## 9. 네이밍

| 대상 | 규칙 | 예 |
|---|---|---|
| 패키지 | 소문자 한 단어 | `appointment`, `notify` |
| Controller / Service / Repository | `<기능 또는 엔티티>` + 역할 | `AppointmentController`, `PhotoService`, `LevelPhotoRepository` |
| 엔티티 | 단수 명사 | `Appointment`, `LevelPhoto` |
| 요청 DTO | `<동작><대상>Request` | `CreateAppointmentRequest`, `SubmitLevelRequest` |
| 응답 DTO | `<대상>Response` | `AppointmentResponse`, `LevelPhotoResponse` |
| enum 상수 | `UPPER_SNAKE_CASE`, JSON으로는 소문자 | `AppointmentStatus.COLLECTING` → `"collecting"` |
| 에러 코드 | `<대상>_<상태>` | `APPOINTMENT_NOT_FOUND` |
| 메서드 | 조회 `get`/`find`, 생성 `create`, 수정 `update`, 삭제 `delete` | `findByInviteCode` |
| 마이그레이션 | `V<번호>__<설명>.sql` | `V2__create_appointments.sql` |
| TODO | `TODO(분류): 내용` (앱과 같아요) | `TODO(algo): 보정량 확정 후 교체` |

`get`은 없으면 예외를 던지고, `find`는 없으면 `null`을 돌려줘요.

## 10. 코드 스타일과 PR

- Kotlin 공식 코딩 컨벤션을 따르고, ktlint로 검사해요. `./gradlew check`에 포함돼요.
- 의존성은 생성자로 주입해요. `@Autowired` 필드 주입은 쓰지 않아요.
- `!!`는 쓰지 않아요. 값이 없을 수 있으면 `?:`로 예외를 던져요.
- 로그는 SLF4J를 쓰고 `println`은 쓰지 않아요. 토큰, 비밀번호, 이메일은 로그에 남기지 않아요.
- 브랜치, 커밋 메시지, 리뷰 규칙은 루트 README의 협업 규칙을 따라요 (#5에서 정하는 중이에요).
- 브랜치·커밋·Issue의 **영역 이름**은 기능 패키지 이름을 써요: `auth`, `onboarding`, `appointment`, `scale`, `feedback`, `photo`, `notify`, `friend`. `common/`, 뼈대, 빌드 설정, 여러 패키지에 걸친 작업은 `server`를 써요.
  - 예: `feat(scale): 최소제곱 회귀 추가 (#12)`, `fix(photo): 4번째 업로드에 409 반환 (#21)`, `chore(server): ktlint 설정 추가 (#9)`
- PR을 올리기 전에 `./gradlew check`가 통과해야 해요.
