# 기능 간 호출 계약

> 서버 안의 기능 패키지끼리 주고받는 값의 예시예요. 서버가 Spring Boot 앱 하나가 되면서(Issue #6) 예전의 `/internal/*` HTTP API는 **Service 메서드 호출**로 바뀌었어요. 주고받는 필드는 그대로예요.
> 상대 기능이 완성되기 전에는 이 예시대로 고정값을 돌려주는 가짜 Service로 개발해요.
> 필드 추가나 형식 변경은 PR로 이 문서를 고쳐요. **바꿀 때는 호출하는 쪽 담당자를 리뷰어로 지정해요.**
> 전체 구조는 [`../plan/PLAN.md`](../plan/PLAN.md) §5, 서버 규칙은 [`../server/docs/conventions.md`](../server/docs/conventions.md)를 보세요.

> **결정·구현 상태 (2026-11-29 KST):** #20의 스케줄러 위치·조회 조건 수정안은 [마지막 의견](https://github.com/KkuLevel/kkulevel-app/issues/20#issuecomment-7209355618) 이후 48시간(2026-11-29 12:53:43 KST)이 지났고 추가 반대 의견이 없어 협업 규칙에 따라 확정으로 반영해요. #71·#90은 dev에 병합됐어요. 아직 dev에 없는 변경과 닉네임 조회 제안은 해당 절에 따로 표시해요. 결정 Issue는 문서 PR 병합 뒤 정리해요.

## 공통 규칙

- 다른 기능은 그 기능의 `Service` 공개 메서드로만 불러요. Repository와 엔티티를 직접 쓰지 않아요.
- 아래 JSON은 메서드가 주고받는 값의 필드 구성을 보여 주는 예시예요. 실제 코드에서는 같은 필드를 가진 Kotlin 클래스를 써요 (`user_id` → `userId`).
- 레벨·점수는 모두 1~5 정수예요. `common_score`만 실수예요.
- 실패는 `ApiException(ErrorCode.XXX)`로 던져요. 잡지 않으면 앱에는 아래 형식으로 나가요.

```json
{ "error": { "code": "INVALID_REQUEST", "message": "level must be between 1 and 5" } }
```

| 상태 | 언제 |
|---|---|
| 400 | 형식 오류 (필드 누락, 범위 밖 값) |
| 404 | 대상 없음 (예: 스케일이 없는 사용자) |
| 409 | 상태 충돌 (예: 이미 제출한 피드백) |
| 422 | 형식은 맞지만 처리 불가 (예: 스케일 학습 불가) |

## 한눈에 보기

| # | 호출하는 쪽 → 받는 쪽 | 메서드 | 가짜 Service의 결과 |
|---|---|---|---|
| 1 | onboarding → scale | `ScaleService.fit(userId, pairs)` | `a=1, b=0` |
| 2 | appointment → scale | `ScaleService.computeCommonLevel(appointmentId, participants)` | 입력 평균을 반올림해 모두에게 같은 값 |
| 3 | appointment → notify | `NotifyService.send(userIds, appointmentId, content)` | 저장·발송 없이 `Unit` |
| 4 | feedback → scale | `ScaleService.applyFeedback(userId, appointmentId, answer)` | offset 0 그대로 |
| 5 | feedback → appointment | `AppointmentService.findPastAppointments(userId)` | 빈 목록 |
| 6 | feedback → appointment | `AppointmentService.findFeedbackTargets(startedAfter, startedBefore)` | 빈 목록 |
| 7 | feedback → notify | `NotifyService.send(userIds, appointmentId, content)` | 저장·발송 없이 `Unit` |
| 8 | feedback → notify | `NotifyService.findSentAppointmentIds(appointmentIds, type)` | 빈 Set |
| 9 | appointment → auth | `UserService.findNicknames(userIds)` | 빈 Map |
| 10 | appointment → scale | `ScaleService.hasScale(userId)` | `true` |
| 11 | friend → auth | `UserService.findActiveUsers(userIds)` | 가짜 없이 처음부터 구현 |
| 12 | friend → auth | `UserService.findActiveByFriendCode(rawCode)` | 가짜 없이 처음부터 구현 |
| 13 | friend → auth | `UserService.getOrAssignFriendCode(userId)` | 가짜 없이 처음부터 구현 |
| 14 | friend → appointment | `AppointmentService.countSharedAppointments(userId, otherUserIds)` | 가짜 없이 처음부터 구현 |
| 15 | auth → friend·notify·photo (이벤트) | `UserWithdrawnEvent(userId)` | 가짜 없이 처음부터 구현 |
| 16 | friend → notify | `NotifyService.send(userIds, null, content)` | 가짜 없이 처음부터 구현 |
| 17 | photo → auth | `UserService.findWithdrawnUserIds(userIds)` | 가짜 없이 처음부터 구현 |
| 18 | photo → auth | `UserService.findActiveUsers(userIds)` | 가짜 없이 처음부터 구현 |

5~7행의 역할 분담은 #20에 따라 확정됐어요. 스케줄러는 feedback에 두므로 이전 제안의 `scheduler(notify) → notify` 행은 쓰지 않아요. 8행은 #71, 스케줄러는 #90으로 dev에 병합됐어요. 9행은 auth에 구현됐고, appointment가 참여자 목록과 `other_nicknames`에 써요 (§7, #162). 10행은 dev에 구현돼 있으며 결과 계산 전에 사용해요 (§2). 11~14행은 friend가 쓰는 호출이고 §8에 있어요 (#295). 15행은 메서드 호출이 아니라 Spring 애플리케이션 이벤트예요 (§9, #296). 16행은 친구 요청 알림이고 §3에 있어요 (#297). 17·18행은 photo가 `PHOTO_DIR`의 사용자 폴더가 탈퇴한 사용자 것인지 확인할 때 써요 (§8·§9, #316).

`scale`과 `notify`는 다른 기능을 호출하지 않아요. notify는 §9의 탈퇴 이벤트를 받기만 해요.

---

## 1. 스케일 학습 · onboarding → scale

`ScaleService.fit(userId, pairs)` (예전: `POST /internal/scales/{user_id}/fit`)

온보딩 평가를 저장(덮어쓰기)한 직후 호출해요. 기존 스케일이 있으면 덮어써요.

입력 (`ref_level`은 기준 착장의 기준 레벨, `score`는 사용자가 매긴 점수):

```json
{
  "pairs": [
    { "outfit_id": 1, "ref_level": 1, "score": 1 },
    { "outfit_id": 2, "ref_level": 2, "score": 1 },
    { "outfit_id": 3, "ref_level": 3, "score": 2 },
    { "outfit_id": 4, "ref_level": 4, "score": 3 },
    { "outfit_id": 5, "ref_level": 5, "score": 4 }
  ]
}
```

결과:

```json
{ "user_id": 42, "a": 0.8, "b": 0.0, "feedback_offset": 0.0, "updated_at": "2026-11-12T17:20:00+09:00" }
```

실패 `SCALE_NOT_FITTABLE` (422): 점수가 전부 같거나 학습한 기울기가 `a < 0.3`이면 학습할 수 없어요. `a = 0.3`은 이 하한 조건으로 실패하지 않아요 (#20 3번). 온보딩 평가 저장과 `fit`은 한 트랜잭션으로 묶어요. 422가 나면 평가 저장도 롤백하고 기존 스케일은 그대로 남겨요. 현재 수축 최소제곱(#44·#55) 구현도 이 하한을 사용해요.

```json
{ "error": { "code": "SCALE_NOT_FITTABLE", "message": "all scores are identical" } }
```

이 에러가 그대로 앱에 나가고, 앱은 재평가를 요청해요.

---

## 2. 공통 레벨 계산 · appointment → scale

`ScaleService.computeCommonLevel(appointmentId, participants)` (예전: `POST /internal/common-level`)

참여 중인 사람이 2명 이상이고 전원이 제출하면 호출해요 (#80). 약속을 만든 사람이 제출한 사람만으로 결과를 낼 때(`POST /appointments/{id}/close`, #82)도 제출한 사람만 넘겨 호출해요. scale은 DB에 쓰지 않고 계산 결과만 돌려줘요. 저장은 appointment가 해요.

입력:

```json
{
  "appointment_id": 7,
  "participants": [
    { "user_id": 42, "level": 3 },
    { "user_id": 51, "level": 4 },
    { "user_id": 63, "level": 2 }
  ]
}
```

결과 (`result_level`은 각자 자기 스케일로 되돌린 값이라 사람마다 다를 수 있어요):

```json
{
  "appointment_id": 7,
  "common_score": 3.25,
  "results": [
    { "user_id": 42, "result_level": 3 },
    { "user_id": 51, "result_level": 4 },
    { "user_id": 63, "result_level": 3 }
  ]
}
```

실패 `SCALE_NOT_FOUND` (404. 스케일이 없는 참여자, 즉 온보딩을 안 한 사용자가 있을 때):

```json
{ "error": { "code": "SCALE_NOT_FOUND", "message": "user 63 has no scale" } }
```

### 스케일 존재 확인

```kotlin
fun hasScale(userId: Long): Boolean
```

사용자의 스케일이 있으면 `true`, 없으면 `false`예요. 없는 사용자 id도 스케일이 없으면 `false`이며, 이 메서드는 예외 대신 존재 여부만 반환해요. 가짜 Service는 `true`를 돌려줘요.

appointment는 결과 계산 전에 제출한 참여자의 스케일을 확인해요. 하나라도 없으면 계산을 건너뛰고 제출은 저장하며 약속을 `collecting`으로 유지해요 (#80). `ScaleService`는 `@Transactional`이므로 같은 트랜잭션에서 `computeCommonLevel`이 예외를 던지면 호출자가 잡아도 rollback-only가 되어 제출 저장까지 실패할 수 있어요. 이를 피하려고 `hasScale`로 먼저 확인해요.

생성·입장에서 `hasScale`이 false면 `SCALE_REQUIRED`(409)로 막아요 (#86). 이미 참여 중인 사용자의 재입장, 초대 미리보기, 거절, 레벨 제출은 이 차단 대상에 넣지 않아요. 이 차단과 최소 인원·계산 실패 처리는 #17로 확정됐어요 (정책서 C-9~C-11).

---

## 3. 알림 발송 · appointment/feedback/friend → notify

```kotlin
fun send(userIds: Collection<Long>, appointmentId: Long?, content: NotificationContent): Unit
```

`appointmentId`는 약속 알림이면 그 약속 id이고, 약속과 상관없는 친구 요청 알림이면 `null`이에요 (#297). `notifications`의 CHECK(V18)도 `friend_request`일 때만 `null`을 받아요.

호출하는 쪽은 상황에 맞는 `notify.dto.NotificationContent`를 넘겨요. #19의 `type`·`params` 예시는 실제 Kotlin 코드에서는 아래 타입으로 표현해요. `title`, `body`, `data.screen`을 직접 넘기지 않아요.

| content | 필요한 값 | type | screen |
|---|---|---|---|
| `NotificationContent.Submitted` | `appointmentTitle`, `submittedCount`, `totalCount` | `submitted` | `level_input` (05) |
| `NotificationContent.Result` | `appointmentTitle` | `result` | `result` (06) |
| `NotificationContent.FeedbackRequest` | `appointmentTitle` | `feedback_request` | `feedback` (07-B) |
| `NotificationContent.FriendRequest` | `requesterId`, `requesterNickname` (없으면 `null`) | `friend_request` | `friends` (09 친구 탭) |

friend는 `POST /friends`가 새 요청(`pending`)을 만들었을 때만 받는 사람 한 명에게 보내요. 상대가 먼저 보낸 요청이 있어 바로 `accepted`가 되면 보내지 않아요 (정책서 N-14). 요청한 사람의 닉네임은 §8의 `UserService.findActiveUsers`로 읽어요.

```kotlin
notifyService.send(listOf(targetId), null, NotificationContent.FriendRequest(requesterId = 11L, requesterNickname = "지훈"))
```

`requesterId`는 `notifications.actor_user_id`에 저장해요(V18). 같은 `requesterId`가 같은 받는 사람에게 24시간 안에 이미 `friend_request` 알림을 남겼으면 notify는 그 받는 사람의 기록과 푸시를 모두 건너뛰어요. 요청 → 취소 → 요청을 되풀이해도 알림이 계속 나가지 않게 하려는 거예요. friend는 이 확인을 하지 않고 그대로 `send`를 불러요. 약속 알림은 `actor_user_id`가 없어서 거르지 않아요.

`send`는 첫머리에서 `appointmentId`가 `null`인지와 `content`가 친구 요청인지가 맞는지 확인하고, 어긋나면 저장 전에 `IllegalArgumentException`을 던져요.

```kotlin
notifyService.send(
    userIds = listOf(51L, 63L),
    appointmentId = 7L,
    content = NotificationContent.Submitted(
        appointmentTitle = "토요일 성수 브런치",
        submittedCount = 2,
        totalCount = 3,
    ),
)
```

notify가 문구와 화면 매핑을 정하고 `notifications`에 `title`, `body`를 함께 저장해 보낸 문구를 남겨요. 약속 초대(`invite`)와 이벤트·소식은 보내지 않기로 해서(#297) `NotificationContent`에 없어요. 받는 사용자 id는 중복을 제거하고, 빈 목록이면 저장·발송하지 않아요.

### 저장과 커밋 이후 발송 (#16)

1. 호출한 쪽의 트랜잭션 안에서 `send`를 불러요. notify는 같은 트랜잭션에 참여해 `notifications`를 저장해요. 호출한 쪽이 롤백되면 알림 기록도 함께 롤백돼요.
2. `send` 안에서 `TransactionSynchronization`을 등록하고, 커밋에 성공한 뒤 `afterCommit`에서 FCM만 발송해요. 커밋이 실패하면 푸시는 나가지 않아요. 호출하는 쪽에서 이벤트나 리스너를 따로 만들지 않아요.
3. 외부 트랜잭션 없이 부르면 `send`가 새 트랜잭션을 열어 기록을 저장하고, 그 트랜잭션이 커밋된 직후 발송해요.
4. MVP는 동기 발송이에요. 커밋 뒤여도 푸시 시간만큼 응답이 늦어질 수 있어요. 비동기 처리는 필요할 때 별도로 검토해요.

FCM 발송 실패는 notify가 잡아서 로그로 남기고 예외를 호출자에게 전파하지 않아요. **알림 기록 저장의 DB 오류는 전파되며 호출한 쪽의 트랜잭션도 실패할 수 있어요** (현재 구현의 구분). 무효 토큰은 notify가 새 트랜잭션에서 지워요. 토큰이 없는 사용자도 알림 기록은 남아요.

받는 사람이 12 설정에서 그 종류의 푸시를 끄면(`notification_settings`, #274) 기록은 남기고 그 사람의 기기로는 푸시만 보내지 않아요. 기록을 남기는 이유는 두 가지예요. 11 알림 목록에 보여야 하고, 피드백 요청 스케줄러가 아래 `findSentAppointmentIds`로 이미 보낸 약속을 거르기 때문이에요. 호출하는 쪽은 설정을 확인하지 않고 그대로 `send`를 불러요.

반환값은 `Unit`이에요. 발송은 커밋 이후에 일어나므로 `saved`, `sent`, `failed_tokens`를 돌려주지 않고 notify가 로그로 결과를 남겨요.

FCM data payload는 아래와 같아요. 모든 값은 문자열이며 `appointment_id`도 문자열이에요. 친구 요청처럼 약속이 없으면 `appointment_id` 키를 빼요.

```json
{ "type": "submitted", "appointment_id": "7", "screen": "level_input" }
{ "type": "friend_request", "screen": "friends" }
```

### 이미 알림을 기록한 약속 일괄 조회 (#63, PR #71 dev 반영)

```kotlin
fun findSentAppointmentIds(appointmentIds: Collection<Long>, type: NotificationType): Set<Long>
```

입력 약속 중 해당 `type`의 `notifications` 기록이 한 명에게라도 있는 약속 id만 중복 없이 돌려줘요. 누구에게 보냈는지는 보지 않고 **약속 단위**로 판단해요. FCM 수신 성공 여부를 뜻하지 않아요. 다른 type의 기록만 있으면 포함하지 않아요. 빈 입력은 쿼리 없이 빈 Set을 돌려줘요. 읽기 전용 트랜잭션으로 조회해요.

feedback은 이 메서드로 이미 요청을 기록한 약속을 한 번에 제외해요. 예전 제안의 `hasSent(appointmentId, type)` 대신 이 계약을 써요.

---

## 4. 피드백 보정 · feedback → scale

`ScaleService.applyFeedback(userId, appointmentId, answer)` (예전: `POST /internal/scales/{user_id}/feedback`)

사용자가 07-B에서 피드백을 제출하면 저장한 뒤 호출해요. `answer`는 "상대들(그룹 전체)이 나보다…"의 답이에요.

`answer`: `more`(더 꾸몄어) · `similar`(비슷해) · `less`(덜 꾸몄어)

입력:

```json
{ "appointment_id": 7, "answer": "more" }
```

결과:

```json
{ "user_id": 42, "feedback_offset": 0.2, "updated_at": "2026-11-13T09:05:00+09:00" }
```

중복 방지는 **feedback**이 맡아요 (#18). `appointment_feedbacks`의 `UQ(appointment_id, user_id)`로 저장 단계에서 막고, 중복이면 `POST /feedback`이 `FEEDBACK_ALREADY_SUBMITTED`(409)를 돌려줘요. MVP에서는 기존 피드백을 수정할 수 없어요.

`applyFeedback`은 받은 대로 반영하고 중복 여부를 판단하지 않아요. `FEEDBACK_ALREADY_APPLIED`는 사용하지 않아요. `answer`는 Kotlin에서 `scale.domain.FeedbackAnswer` enum이고, `similar`이면 `feedback_offset`이 바뀌지 않아요.

피드백 저장과 `applyFeedback`은 **한 트랜잭션**으로 묶어요. 보정에 실패하면(예: `SCALE_NOT_FOUND`, 404) 피드백 저장도 롤백돼서 다시 제출할 수 있어요.

---

## 5. 지난 약속 조회 · feedback → appointment

> #20의 조회 조건 수정안을 반영했어요. 아래 시그니처와 반환값은 dev에 병합된 #62의 현재 구현과 같아요.

```kotlin
fun findPastAppointments(userId: Long): List<PastAppointment>
```

`GET /feedback/pending`(03 홈 배너, 07-B)에 써요. 내가 참여 중(`joined`)이고 시작 시각이 지난(`starts_at < 지금`) `resulted`·`done` 약속을 시작 시각이 최근인 순서로 돌려줘요. `collecting`·`cancelled`, 내가 거절한 약속, 아직 시작 전인 약속은 제외해요. 내가 레벨을 제출하지 않은 약속도 포함해요. 이미 피드백을 남긴 약속은 feedback이 자기 테이블로 걸러요.

```json
[
  {
    "appointment_id": 7,
    "title": "토요일 성수 브런치",
    "starts_at": "2026-11-21T11:30:00+09:00",
    "status": "resulted",
    "my_level": 4,
    "other_nicknames": ["민지", "서연"]
  }
]
```

- `my_level`은 내 **결과 레벨**(`result_level`)이에요. 선택 레벨이 아니며 결과가 없으면 `null`이에요.
- `other_nicknames`는 나를 뺀 참여 중인 사람의 닉네임이에요. 참여한 순서이고, `UserService.findNicknames`(§7)로 채워요. 닉네임을 정하기 전인 사람(01-C 전)은 빠지고, 거절한 사람은 들어가지 않아요 (#162).
- 다른 참여자의 선택·결과 레벨을 담을 필드는 두지 않아요.
- 배너 조회는 시작 시각이 지나면 가능해요. 다음 날 10시 기준은 요청 푸시에만 적용해요.

---

## 6. 피드백 요청 대상 조회와 스케줄러 · feedback → appointment/notify

> 스케줄러는 #20에 따라 feedback에 둬요. 조회(#62), 중복 기록 조회(#71), 스케줄러(#90), 늦게 나온 결과 처리(#100)는 dev에 병합됐어요.

```kotlin
fun findFeedbackTargets(
    startedAfter: OffsetDateTime,
    startedBefore: OffsetDateTime,
): List<FeedbackTarget>
```

`startedAfter <= max(starts_at, resulted_at) < startedBefore`인 `resulted`·`done` 약속을 시작 시각이 오래된 순서로 돌려줘요. `resulted_at`이 없으면 시작 시각을 써요. 하한은 포함하고 상한은 제외해요. 약속이 지난 뒤 결과가 나와도 두 시각 중 늦은 쪽의 다음 날 10:00(KST) 이후에 요청할 수 있어요 (#100). 하한이 상한보다 늦거나 같으면 빈 목록이에요. 시간 범위는 feedback이 계산하고 appointment는 범위 조건으로 조회해요.

```json
[{ "appointment_id": 7, "title": "토요일 성수 브런치", "user_ids": [42, 51, 63] }]
```

`user_ids`는 참여 중(`joined`)인 전원이에요. 레벨을 내지 않은 사람도 포함하고 거절한 사람은 제외해요. 이미 요청을 보냈는지는 appointment가 판단하지 않아요.

feedback에 둔 스케줄러는 10분마다 아래 순서로 처리해요 (#65·#90).

1. 주입받은 `Clock`으로 `Asia/Seoul` 시각을 계산해요. 현재 시각이 10:00 이상이면 오늘 00:00, 10:00 전이면 어제 00:00을 `startedBefore`로 정해요. `startedAfter`는 그 시각 3일 전이에요. 약속 다음 날 10:00(KST) 이후 첫 실행에서 요청하고, 서버 중단에 대비해 최근 3일 범위를 다시 확인해요.
2. `findFeedbackTargets(startedAfter, startedBefore)`로 대상을 받아요. #62는 이미 두 시각을 받으므로 스케줄러에서 별도 하한 필터를 넣지 않아요.
3. `findSentAppointmentIds(ids, NotificationType.FEEDBACK_REQUEST)`로 이미 기록한 약속을 한 번에 제외해요.
4. 남은 약속마다 `send(userIds, appointmentId, NotificationContent.FeedbackRequest(title))`를 불러요. 전체 실행을 한 트랜잭션으로 묶지 않으며, 약속 하나의 저장 실패는 로그를 남기고 다음 약속을 처리해요.

예: 11-28 09:50의 상한은 11-27 00:00(KST), 11-28 10:00의 상한은 11-28 00:00(KST)이에요. 각 하한은 상한의 3일 전이에요. 중복 제외는 알림 기록 기준이므로 FCM 실패 재시도를 보장하지 않아요. 현재 단일 VM 구성이며 여러 인스턴스의 동시 실행 방지는 별도 계약이 없어요.

---

## 7. 참여자 닉네임 조회 · appointment → auth

#20에서 필요하다고 정했고, #109 리뷰에서 정한 동작대로 auth에 구현했어요 (`auth/service/UserService.kt`).

```kotlin
fun findNicknames(userIds: Collection<Long>): Map<Long, String>
```

- appointment가 약속 응답의 참여자 목록(`participants[].nickname`)과 `other_nicknames`를 채울 때 써요 (#162). 다른 기능의 users Repository·엔티티를 직접 읽지 않아요. 초대 미리보기에는 참여자 목록이 없어서 쓰지 않아요.
- 결과는 `userId → 닉네임`이에요. 호출하는 쪽이 id로 찾아 써요.

| 경우 | 결과 |
|---|---|
| 닉네임이 있는 사용자 | 들어가요 |
| 닉네임이 없는 사용자 (소셜로 가입하고 01-C 전) | 빠져요. 약속에 들어오려면 온보딩까지 마쳐야 해서 실제로는 드물어요 |
| 탈퇴한 사용자 | 들어가요. 탈퇴해도 지난 약속 기록에 보이도록 닉네임을 남겨 둬요 (auth-contract §2.2) |
| 없는 id, 중복 id | 없는 id는 빠지고, 중복은 한 번만 봐요 |
| 빈 입력 | 빈 Map |

- 읽기 전용 트랜잭션이에요. 호출하는 쪽 트랜잭션 안에서 불러도 돼요.
- 빠진 id를 화면에 어떻게 보일지(예: "알 수 없음")는 호출하는 쪽이 정해요.

---

## 8. 친구 · friend → auth, appointment

#273에서 친구 API를 만들 때는 auth·appointment를 바꾸지 않으려고 friend가 두 기능의 테이블을 SQL로 읽고 썼어요. #295에서 아래 Service 호출로 바꿨고, friend 패키지에는 다른 기능의 테이블을 다루는 SQL이 없어요. auth 김준엽, appointment 최서준이 이 변경에 동의했어요.

```kotlin
// auth/service/UserService.kt
fun findActiveUsers(userIds: Collection<Long>): List<ActiveUser>
fun findWithdrawnUserIds(userIds: Collection<Long>): Set<Long>
fun findActiveByFriendCode(rawCode: String): ActiveUser?
fun getOrAssignFriendCode(userId: Long): String

// appointment/service/AppointmentService.kt
fun countSharedAppointments(userId: Long, otherUserIds: Collection<Long>): Map<Long, Int>
```

`ActiveUser(id, nickname)`은 `auth/dto`에 있어요. `nickname`은 가입 직후에는 null일 수 있어요.

| 메서드 | 동작 | 쓰는 곳 |
|---|---|---|
| `findActiveUsers` | 탈퇴하지 않은 사용자의 id와 닉네임이에요. 탈퇴한 사용자와 없는 id는 빠지고 중복 id는 한 번만 봐요. 빈 입력이면 빈 목록이에요 | 친구 목록, 받은 요청 목록, 친구 요청 알림의 보낸 사람 닉네임(§3), photo의 사진 폴더 정리(§9) |
| `findWithdrawnUserIds` | 탈퇴한 사용자(`users` 행이 있고 `deleted_at`이 있음)의 id예요. 활동 중인 id와 없는 id는 빠지고, 빈 입력이면 빈 Set이에요 | photo의 사진 폴더 정리(§9, #316) |
| `findActiveByFriendCode` | 친구 코드로 탈퇴하지 않은 사용자를 찾아요. 앞뒤 공백은 무시하고 대소문자는 구분하지 않아요. 없거나 탈퇴했으면 `null`이에요 | 요청 보내기 |
| `getOrAssignFriendCode` | 내 친구 코드를 돌려줘요. 없으면 8자리로 만들어 채우고 그 뒤로는 바뀌지 않아요 | `GET /users/me/friend-code` |
| `countSharedAppointments` | 두 사람이 모두 `joined`이고 `cancelled`가 아닌 약속 수예요 (정책서 F-7). 함께한 약속이 없는 사람은 빠지고, 빈 입력이면 빈 Map이에요 | `GET /friends`의 `appointment_count` |

- `findActiveUsers`는 탈퇴한 사람도 돌려주는 `findNicknames`(§7)와 달라요. 탈퇴한 사람을 친구 목록에서 빼야 해서 따로 뒀어요.
- 친구 코드는 글자 32가지(0·O, 1·I 제외) 8자리예요. `users.friend_code`의 UQ(V12)가 겹치는 코드를 막고, 겹치면 그 시도만 롤백한 뒤 새 코드로 최대 5번 다시 해요. 사용자 행이 없으면 다시 하지 않고 `IllegalStateException`으로 바로 실패해요.
- `getOrAssignFriendCode`는 호출한 쪽 트랜잭션을 잠시 멈추고 시도마다 새 트랜잭션을 열어요. UQ 위반이 호출한 쪽 트랜잭션을 망가뜨리지 않게 하려는 거예요. 읽기 전용 트랜잭션 안에서 불러도 돼요. 다만 바깥 트랜잭션을 멈추고 새 트랜잭션으로 쓰므로, 같은 트랜잭션에서 방금 만든(커밋 전) 사용자에게는 쓸 수 없어요.
- `User` 엔티티는 `friend_code`를 `@Column(insertable = false, updatable = false)`로 읽기만 매핑해요. 코드는 `UserRepository.assignFriendCode`(`WHERE friend_code IS NULL`)로만 채워서, 사용자 행 전체를 UPDATE해도 채워진 코드가 null로 덮이지 않아요.
- 나머지 메서드는 읽기 전용 트랜잭션이라 호출하는 쪽 트랜잭션 안에서 불러도 돼요.

---

## 9. 탈퇴 정리 · auth → friend, notify, photo (이벤트)

#296에서 추가했어요. 사용자가 탈퇴하면(`DELETE /users/me`) 다른 기능이 가진 그 사용자의 행도 지워야 해요. auth가 각 기능의 Service를 직접 부르면 friend → auth 호출과 순환이 생겨서, auth는 이벤트를 발행하기만 하고 각 기능이 자기 리스너에서 자기 테이블을 지워요.

```kotlin
// common/event/UserWithdrawnEvent.kt
data class UserWithdrawnEvent(val userId: Long)

// auth/service/UserService.kt의 withdraw
user.withdraw(now)                                  // deleted_at 채우기
eventPublisher.publishEvent(UserWithdrawnEvent(userId))
sessionTokenService.revokeAll(userId)               // 정리가 끝난 뒤에 세션 삭제
```

| 받는 기능 | 리스너 | 지우는 것 |
|---|---|---|
| friend | `friend/service/FriendWithdrawalListener` | `friendships`에서 그 사용자가 들어간 행 전부 (방향·상태 관계없이) |
| notify | `notify/service/NotifyWithdrawalListener` | `device_tokens`의 그 사용자 토큰 전부, `notification_settings`의 그 사용자 줄, `notifications`에서 그 사용자가 보낸(`actor_user_id`) 친구 요청 알림 (#297) |
| photo | `photo/service/PhotoWithdrawalListener` | `level_photos`의 그 사용자 행 전부와 저장 파일(원본·썸네일) |

- **같은 트랜잭션에서 처리해요.** `UserService.withdraw`는 사용자 행에 `deleted_at`을 채운 뒤 같은 트랜잭션 안에서 이벤트를 발행하고, 리스너가 모두 끝나면 세션을 지워요. 리스너는 `@EventListener`(동기)라 그 트랜잭션에 참여해요. 리스너 하나라도 실패하면 세션을 지우기 전에 예외가 나서 탈퇴까지 롤백되고 앱은 500을 받아요. 세션도 남아서 같은 토큰으로 다시 탈퇴할 수 있고, 탈퇴는 됐는데 친구 관계나 기기 토큰이 남는 상태가 생기지 않아요. 커밋 뒤에 처리하면(`AFTER_COMMIT`) 정리가 실패해도 알 수 없고 다시 할 방법이 없어서 쓰지 않았어요.
- 사진 파일은 `PhotoService`의 기존 삭제 경로를 써서 **커밋한 뒤에** 지워요. 롤백되면 파일이 남아요. 커밋 뒤에 파일 하나를 못 지우면 로그만 남기고 나머지 파일을 지워요. 탈퇴 응답은 성공이에요.
- 리스너끼리 순서는 정하지 않았어요. 서로 다른 테이블만 지워서 순서와 관계없어요.
- 이벤트 타입은 `common/event`에 있어요. 리스너는 이벤트를 받기만 하고 auth를 호출하지 않으며, auth 패키지를 import하지도 않아요 (서버 컨벤션 §1).
- 그 사용자가 받은 알림 기록(`notifications`), 약속·피드백 기록, 스케일, 온보딩 평가는 이 이벤트로 지우지 않아요. 지난 약속 기록에 닉네임이 남는 것과 같은 이유예요 (§7).
- 그 사용자가 보낸 친구 요청 알림은 지워요. 친구 요청 자체를 friend가 지우므로 알림만 남으면 받은 사람의 목록(11)에 없는 요청을 가리키는 알림이 남아요 (#297).
- 탈퇴와 동시에 다른 사람이 그 사용자에게 친구 요청을 보내면, 정리한 뒤에 행이 하나 생길 수 있어요. 목록은 탈퇴한 사람을 빼고 보여 줘서(§8 `findActiveUsers`) 화면에는 나오지 않아요.
- 탈퇴하는 본인이 같은 때 보낸 요청(이미 세션 확인을 통과한 `POST /devices`, `POST /photos`)이 정리 뒤에 커밋되면 그 행은 남을 수 있어요.
- #296 전에 탈퇴한 사용자의 행은 `V17__cleanup_withdrawn_user_data.sql`이 한 번 지워요. 사진 파일은 SQL로 지울 수 없어서 photo의 `PhotoFileCleaner`가 지워요 (#316).
  - 서버가 뜰 때 한 번(기동을 막지 않게 스케줄러 스레드에서), 그 뒤로 매일 4시(KST)에 돌아요. `PHOTO_CLEANUP_ENABLED=false`(`kkulevel.photo.cleanup.enabled`)로 꺼요.
  - `UserService.findWithdrawnUserIds`(§8)로 탈퇴가 확인된 사용자(`users` 행이 있고 `deleted_at`이 있음)의 폴더만 통째로 지우고, 폴더마다 userId와 파일 수를 INFO로 남겨요. 탈퇴는 되돌릴 수 없어서 빈 DB나 옛 dump로 떠도 탈퇴하지 않은 사람의 폴더는 지우지 않아요.
  - `users` 행이 없는 사용자의 폴더는 지우지 않고 WARN으로 userId만 남겨요. 사용자 확인 조회가 실패하면 아무것도 지우지 않아요.
  - 활동 중인 사용자의 폴더에서 `level_photos`에 없는 파일은 지우지 않아요. 24시간이 지난 것의 개수와 경로만 INFO로 남겨요(올리는 중인 사진은 파일을 먼저 쓰고 행을 나중에 커밋해요).
  - 이름이 사용자 id가 아닌 폴더, `PHOTO_DIR` 바로 아래 파일, 심볼릭 링크가 가리키는 곳은 건드리지 않아요. `PHOTO_DIR`에는 레벨 사진만 있어요. 프로필 사진(`users.profile_image_path`)은 앱이 보낸 문자열이라 여기 저장하지 않아요.
- 새 기능이 사용자별 데이터를 가지면 같은 방식으로 자기 리스너를 두고 이 표에 더해요.

---

## 변경 이력

| 날짜 | 변경 | 작성 |
|---|---|---|
| 2026-11-12 | 초안 | 손의권 |
| 2026-11-17 | 서비스 간 HTTP API를 기능 간 Service 메서드 호출로 변경 (Issue #6). 필드는 그대로 | PR #8 |
| 2026-11-28 | #70 검토 초안: #16·#18·#19 확정 내용, #20 확인 중인 수정안, #62·#63·#65 계약과 닉네임 조회 제안 정리 | 손의권 |
| 2026-11-29 | #20 확인 기간 종료 반영, #71·#90 dev 반영 표시, hasScale·트랜잭션 주의점 추가, #82·#86·#100의 dev 미반영 상태 구분 | 손의권 |
| 2026-11-29 | #82·#86·#100 dev 반영(#126): close 호출, SCALE_REQUIRED, `max(starts_at, resulted_at)` 범위로 갱신 | 최서준 |
| 2026-12-01 | #17 확정 반영: SCALE_REQUIRED 차단이 정책서 C-9~C-11로 확정됐다고 표시 | 최서준 |
| 2026-12-01 | §7 `UserService.findNicknames` 구현: 닉네임 없는 사용자는 빠지고 탈퇴한 사용자는 들어감 | 김준엽 |
| 2026-12-10 | §5 `other_nicknames`, §7 참여자 목록 닉네임 연결 (#162) | 최서준 |
| 2026-12-12 | §8 friend가 `users`·약속 테이블을 SQL로 읽는 범위 (#273) | 이종원 |
| 2026-12-13 | §8 friend의 `users`·약속 테이블 SQL을 `UserService`·`AppointmentService` 호출로 변경 (#295) | 이종원 |
| 2026-12-13 | §9 탈퇴 이벤트 `UserWithdrawnEvent`와 friend·notify·photo 리스너 (#296) | 이종원 |
| 2026-12-13 | §3 친구 요청 알림 `FriendRequest`(24시간 중복 거르기), `send`의 `appointmentId`를 nullable로, §9 보낸 친구 요청 알림 삭제 (#297) | 이종원 |
| 2026-12-13 | §8 `findWithdrawnUserIds`, §9 `PHOTO_DIR`에 남은 탈퇴한 사용자 폴더 정리 (#316) | 이종원 |
