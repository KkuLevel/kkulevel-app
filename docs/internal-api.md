# 기능 간 호출 계약 (초안)

> 서버 안의 기능 패키지끼리 주고받는 값의 예시예요. 서버가 Spring Boot 앱 하나가 되면서(Issue #6) 예전의 `/internal/*` HTTP API는 **Service 메서드 호출**로 바뀌었어요. 주고받는 필드는 그대로예요.
> 상대 기능이 완성되기 전에는 이 예시대로 고정값을 돌려주는 가짜 Service로 개발해요.
> 필드 추가나 형식 변경은 PR로 이 문서를 고쳐요. **바꿀 때는 호출하는 쪽 담당자를 리뷰어로 지정해요.**
> 전체 구조는 [`../plan/PLAN.md`](../plan/PLAN.md) §5, 서버 규칙은 [`../server/docs/conventions.md`](../server/docs/conventions.md)를 보세요.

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
| 422 | 형식은 맞지만 처리 불가 (예: 스케일 학습 불가) |

## 한눈에 보기

| # | 호출하는 쪽 → 받는 쪽 | 메서드 | 가짜 Service의 결과 |
|---|---|---|---|
| 1 | onboarding → scale | `ScaleService.fit(userId, pairs)` | `a=1, b=0` |
| 2 | appointment → scale | `ScaleService.computeCommonLevel(participants)` | 입력 평균을 반올림해 모두에게 같은 값 |
| 3 | appointment → notify | `NotifyService.send(...)` | 저장·발송 없이 `sent: 0` |
| 4 | feedback → scale | `ScaleService.applyFeedback(userId, appointmentId, answer)` | offset 0 그대로 |

`scale`과 `notify`는 다른 기능을 호출하지 않아요.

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

실패 `SCALE_NOT_FITTABLE` (422. 점수가 전부 같아서 학습 불가 등, 처리 방식은 Issue에서 확정):

```json
{ "error": { "code": "SCALE_NOT_FITTABLE", "message": "all scores are identical" } }
```

이 에러가 그대로 앱에 나가고, 앱은 재평가를 요청해요.

---

## 2. 공통 레벨 계산 · appointment → scale

`ScaleService.computeCommonLevel(participants)` (예전: `POST /internal/common-level`)

참여 중인 참여자 전원이 제출하거나, 약속을 만든 사람이 결과를 내면(#36) 제출한 참여자만 넣어 호출해요. scale은 DB에 쓰지 않고 계산 결과만 돌려줘요. 저장은 appointment가 해요.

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

---

## 3. 알림 발송 · appointment → notify

`NotifyService.send(...)` (예전: `POST /internal/notify`)

`notifications`에 저장하고, 등록된 기기 토큰으로 FCM 푸시를 보내요. 알림 설정(확장)이 꺼진 사용자는 저장만 하고 푸시는 보내지 않아요.

`type`: `submitted`(입력 완료) · `result`(결과) · `feedback_request`(피드백 요청) · `invite`(확장)

입력:

```json
{
  "type": "result",
  "user_ids": [42, 51, 63],
  "appointment_id": 7,
  "title": "결과가 나왔어요",
  "body": "'토요일 성수 브런치' 꾸밈 레벨을 확인해 보세요",
  "data": { "screen": "result", "appointment_id": 7 }
}
```

`data`는 앱이 푸시를 탭했을 때 이동할 화면 정보예요. `screen`: `level_input`(05) · `result`(06) · `feedback`(07-B)

결과:

```json
{ "saved": 3, "sent": 2, "failed_tokens": [] }
```

`sent`가 `saved`보다 작은 건 정상이에요 (토큰이 없거나 알림을 끈 사용자). 만료된 토큰은 notify가 `device_tokens`에서 지워요.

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

같은 약속의 피드백이 다시 오면 중복으로 반영하지 않도록 `appointment_id`로 구분해요 (`FEEDBACK_ALREADY_APPLIED`, 409).

---

## 변경 이력

| 날짜 | 변경 | 작성 |
|---|---|---|
| 2026-11-12 | 초안 | 손의권 |
| 2026-11-17 | 서비스 간 HTTP API를 기능 간 Service 메서드 호출로 변경 (Issue #6). 필드는 그대로 | PR #8 |
