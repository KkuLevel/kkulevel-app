# ERD

> 테이블과 컬럼은 [`plan/PLAN.md`](../plan/PLAN.md) §6과 같아요. 이 문서는 §6에 없는 **테이블 사이의 관계**와 **쓰기 담당 기능**을 보여 줘요.
> 컬럼을 추가하거나 바꿀 때는 PLAN §6과 이 문서를 같은 PR에서 고쳐요.
> 용어는 [`glossary.md`](./glossary.md), 동작 규칙은 [`policy.md`](./policy.md)를 보세요.

## 다이어그램

`PK`=기본키, `UK`=유니크 조건(PLAN §6의 `UQ`), `FK`=다른 테이블의 id를 가리키는 컬럼이에요. 컬럼 여러 개를 묶은 유니크 조건은 아래 [키와 유니크 조건](#키와-유니크-조건) 표에 있어요.

```mermaid
erDiagram
    users ||--o{ onboarding_ratings : "평가한다"
    reference_outfits ||--o{ onboarding_ratings : "평가받는다"
    users ||--o| user_scales : "스케일을 가진다"
    users ||--o{ appointments : "만든다"
    appointments ||--|{ appointment_participants : "참여자를 가진다"
    users ||--o{ appointment_participants : "참여한다"
    appointments ||--o{ appointment_feedbacks : "피드백을 받는다"
    users ||--o{ appointment_feedbacks : "남긴다"
    users ||--o{ level_photos : "등록한다"
    users ||--o{ device_tokens : "기기를 등록한다"
    users ||--o{ notifications : "받는다"
    users ||--o{ notifications : "친구 요청을 보낸다"
    appointments ||--o{ notifications : "알림이 생긴다"
    users ||--o| notification_settings : "설정한다"
    users ||--o{ friendships : "요청하거나 차단한다"
    users ||--o{ friendships : "요청받거나 차단당한다"

    users {
        bigint id PK
        text email UK
        text password_hash
        text login_type "email, kakao, google, apple"
        text nickname
        text profile_image_path
        text friend_code UK
        timestamptz created_at
        timestamptz deleted_at
    }

    reference_outfits {
        bigint id PK
        text image_path
        int level "1~5, 기준 레벨"
        int display_order
        text tags
    }

    onboarding_ratings {
        bigint user_id FK
        bigint outfit_id FK
        int score "1~5, 내 점수"
        timestamptz rated_at
    }

    level_labels {
        int level PK "1~5"
        text label
    }

    user_scales {
        bigint user_id PK, FK
        float a
        float b
        float feedback_offset
        timestamptz updated_at
    }

    appointments {
        bigint id PK
        bigint creator_id FK
        text title
        timestamptz starts_at
        text place "nullable"
        text invite_code UK
        text status "collecting, resulted, cancelled, done"
        float common_score "nullable, 공통 레벨"
        timestamptz resulted_at
        timestamptz created_at
    }

    appointment_participants {
        bigint appointment_id FK
        bigint user_id FK
        text status "joined, declined"
        int selected_level "1~5, nullable, 선택 레벨"
        timestamptz submitted_at
        int result_level "1~5, nullable, 결과 레벨"
        timestamptz joined_at
    }

    appointment_feedbacks {
        bigint appointment_id FK
        bigint user_id FK
        text answer "more, similar, less"
        timestamptz created_at
    }

    level_photos {
        bigint id PK
        bigint user_id FK
        int level "1~5"
        int slot "1~3"
        text image_path
        text thumb_path
        timestamptz created_at
    }

    device_tokens {
        bigint user_id FK
        text token UK
        text platform "ios, android"
        timestamptz updated_at
    }

    notifications {
        bigint id PK
        bigint user_id FK
        text type "submitted, result, feedback_request, friend_request"
        bigint appointment_id FK "friend_request면 null"
        bigint actor_user_id FK "친구 요청을 보낸 사람, 약속 알림은 null"
        text title
        text body
        timestamptz read_at
        timestamptz created_at
    }

    friendships {
        bigint id PK
        bigint user_id FK "요청한 사람, 차단이면 차단한 사람"
        bigint friend_id FK "받은 사람, 차단이면 차단당한 사람"
        text status "pending, accepted, blocked"
        timestamptz created_at
    }

    notification_settings {
        bigint user_id PK, FK
        boolean submitted
        boolean result
        boolean feedback_request
        boolean friend_request
        timestamptz updated_at
    }
```

- 컬럼 타입은 PLAN §6에 없어서 다이어그램을 그리려고 넣은 값이에요. 실제 타입은 스키마 마이그레이션(V2부터)에서 정해요. 시각은 `timestamptz`, 레벨과 점수는 1~5 `CHECK`를 거는 것만 [서버 컨벤션 §6](../server/docs/conventions.md)에 정해져 있어요.
- `level_labels`는 선으로 잇지 않았어요. `reference_outfits.level`, `selected_level`, `result_level`, `level_photos.level`이 모두 같은 1~5 값이라, 화면에서 레벨 숫자로 문구를 찾아 써요.
- `notifications.appointment_id`는 약속 알림에만 있어요. 친구 요청 알림(`friend_request`)은 약속과 상관없어서 null이고, CHECK가 `friend_request`일 때만 null을 받아요. `actor_user_id`는 친구 요청을 보낸 사람이에요. 같은 사람이 같은 사람에게 24시간 안에 친구 요청 알림을 다시 남기지 않게 거를 때 써요 (V18, #297).
- `notification_settings`는 확장 범위(12 설정)예요. 푸시 종류(`submitted`, `result`, `feedback_request`, `friend_request`)마다 켜기·끄기 컬럼이 하나씩 있고, 처음 바꿀 때 줄이 생겨요. 줄이 없으면 모두 켠 것으로 봐요 (V16, #274). `friend_request`는 V18(#297)에서 더했고 기존 줄도 켠 값으로 채웠어요. 끈 종류도 `notifications`에는 기록해요.
- 사용자는 탈퇴해도 `users` 행을 지우지 않아요. 대신 탈퇴할 때 `friendships`(그 사용자가 들어간 행 전부), `device_tokens`, `notification_settings`, `level_photos`의 그 사용자 행과 그 사용자가 보낸 친구 요청 알림(`notifications.actor_user_id`)을 같은 트랜잭션에서 지워요. auth가 발행한 탈퇴 이벤트를 각 기능이 받아서 지워요 ([`internal-api.md`](./internal-api.md) §9, #296). 그 전에 탈퇴한 사용자의 행은 V17이 지웠어요.
- `friendships`는 확장 범위(09 친구)예요 (V15, #273). 두 사람 사이의 관계는 방향과 관계없이 행 하나예요. 요청을 수락하면 `pending`이 `accepted`로 바뀌고, 거절·삭제하면 행을 지워요. 차단하면 그 행을 차단한 사람이 `user_id`인 `blocked` 행으로 바꾸고, 보낸 요청을 취소하거나 차단을 풀면 행을 지워요 (#296). 차단을 따로 테이블로 두지 않은 건 한 사이에 상태가 하나뿐이고, 동시에 서로 요청해도 UQ 하나로 한 행만 남기기 위해서예요.

## 관계

| 관계 | 가리키는 컬럼 | 수 | 설명 |
|---|---|---|---|
| `users` → `onboarding_ratings` | `user_id` | 1 : 0..N | 사용자가 기준 착장마다 매긴 내 점수 |
| `reference_outfits` → `onboarding_ratings` | `outfit_id` | 1 : 0..N | 착장 하나를 여러 사용자가 평가 |
| `users` → `user_scales` | `user_id` | 1 : 0..1 | 기준 착장 평가를 마쳐야 생김 |
| `users` → `appointments` | `creator_id` | 1 : 0..N | 약속을 만든 사람 |
| `appointments` → `appointment_participants` | `appointment_id` | 1 : 1..N | 약속의 참여자 |
| `users` → `appointment_participants` | `user_id` | 1 : 0..N | 사용자가 참여한 약속 |
| `appointments` → `appointment_feedbacks` | `appointment_id` | 1 : 0..N | 약속에 남긴 피드백 |
| `users` → `appointment_feedbacks` | `user_id` | 1 : 0..N | 사용자가 남긴 피드백 |
| `users` → `level_photos` | `user_id` | 1 : 0..15 | 레벨 5개 × 슬롯 3개 |
| `users` → `device_tokens` | `user_id` | 1 : 0..N | 사용자의 기기 |
| `users` → `notifications` | `user_id` | 1 : 0..N | 받은 알림 |
| `users` → `notifications` | `actor_user_id` | 1 : 0..N | 확장. 보낸 친구 요청 알림 |
| `appointments` → `notifications` | `appointment_id` | 1 : 0..N | 약속에서 생긴 알림. 친구 요청 알림은 약속이 없어요 |
| `users` → `notification_settings` | `user_id` | 1 : 0..1 | 확장. 설정을 바꾼 적이 있는 사용자만 있어요 |
| `users` → `friendships` | `user_id`, `friend_id` | 1 : 0..N | 확장. 요청한(차단한) 사람과 받은(차단당한) 사람 |

다른 기능의 테이블을 가리키는 컬럼은 엔티티에서 연관 관계를 맺지 않고 id 값(`userId: Long`)만 가져요 ([서버 컨벤션 §6](../server/docs/conventions.md)).

## 키와 유니크 조건

| 테이블 | PK | UQ | 조건이 지키는 규칙 |
|---|---|---|---|
| `users` | id | email, friend_code | 이메일 하나에 계정 하나 |
| `reference_outfits` | id | | |
| `onboarding_ratings` | | (user_id, outfit_id) | 착장마다 내 점수는 하나. 재평가하면 덮어씀 |
| `level_labels` | level | | 레벨마다 문구 하나 |
| `user_scales` | user_id | | 사용자마다 스케일 하나 |
| `appointments` | id | invite_code | 초대 코드로 약속 하나를 찾음 |
| `appointment_participants` | | (appointment_id, user_id) | 한 약속에 같은 사용자는 한 번만 참여 |
| `appointment_feedbacks` | | (appointment_id, user_id) | 약속 하나에 피드백은 사용자마다 하나 |
| `level_photos` | id | (user_id, level, slot) | 레벨당 최대 3장 |
| `device_tokens` | | token | 토큰 하나는 사용자 한 명에게만 등록 |
| `notifications` | id | | |
| `notification_settings` | user_id | | 사용자마다 설정 하나 |
| `friendships` | id | (LEAST(user_id, friend_id), GREATEST(user_id, friend_id)) | 두 사람 사이의 관계는 방향과 관계없이 하나 |

PK 칸이 빈 테이블은 PLAN §6에 PK가 적혀 있지 않은 테이블이에요. `id`를 따로 둘지 UQ 컬럼을 PK로 쓸지는 스키마 마이그레이션에서 정하고, 정하면 PLAN §6과 이 표에 적어요.

## 쓰기 담당 기능

테이블마다 쓰는 기능은 하나예요. 다른 기능은 그 기능의 Service를 호출해서 읽어요 (PLAN §5).

| 테이블 | 쓰기 담당 기능 | 담당 | 읽는 기능 |
|---|---|---|---|
| `users` | auth | 김준엽 | 전체 (id만 참조), friend (`UserService`로 친구 코드·닉네임·탈퇴 여부) |
| `reference_outfits` | onboarding (시드 데이터) | 김준엽, 시드는 이종원 | onboarding |
| `onboarding_ratings` | onboarding | 김준엽 | onboarding |
| `level_labels` | onboarding (시드 데이터) | 김준엽, 시드는 이종원 | onboarding |
| `user_scales` | scale | 이종원 | scale |
| `appointments` | appointment | 최서준 | appointment, feedback |
| `appointment_participants` | appointment | 최서준 | appointment, friend (함께한 약속 수) |
| `appointment_feedbacks` | feedback | 손의권 | feedback |
| `level_photos` | photo | 손의권 | photo |
| `device_tokens` | notify | 손의권 | notify |
| `notifications` | notify | 손의권 | notify |
| `notification_settings` | notify | 손의권 | notify |
| `friendships` | friend | 이종원 | friend |

- 시드 데이터(`reference_outfits`, `level_labels`)는 실행 중에 쓰지 않고 마이그레이션으로 넣어요.
- scale은 `appointments`와 `appointment_participants`에 쓰지 않아요. 공통 레벨과 결과 레벨을 계산해서 돌려주고, 저장은 appointment가 해요 ([`internal-api.md`](./internal-api.md) §2).
- feedback이 약속을 읽는 방법은 Issue #20에서 정하는 중이에요.
- friend는 `users`, `appointments`, `appointment_participants`를 직접 읽거나 쓰지 않고 auth의 `UserService`, appointment의 `AppointmentService`를 호출해요 ([`internal-api.md`](./internal-api.md) §8). `users.friend_code`도 auth가 채워요.
