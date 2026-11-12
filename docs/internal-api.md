# 서비스 간 내부 API 계약 (초안)

> 서비스끼리 주고받는 `/internal/*` API의 요청·응답 예시예요. 상대 서비스가 완성되기 전에는 이 예시대로 고정값을 돌려주는 stub으로 개발해요.
> 필드 추가나 형식 변경은 BE가 PR로 이 문서를 고쳐요. **바꿀 때는 호출하는 쪽 담당자를 리뷰어로 지정해요.**
> 전체 구조는 [`../plan/PLAN.md`](../plan/PLAN.md) §5를 보세요.

## 공통 규칙

- compose 네트워크 안에서만 호출해요: `http://<서비스명>:<포트>/internal/...`. proxy에서 외부로 노출하지 않아요.
- `Content-Type: application/json`, 필드는 `snake_case`, 시각은 ISO 8601 (`+09:00`).
- 레벨·점수는 모두 1~5 정수예요. `common_score`만 실수예요.
- 성공은 `200`, 실패는 아래 형식이에요.

```json
{ "error": { "code": "INVALID_REQUEST", "message": "level must be between 1 and 5" } }
```

| 상태 | 언제 |
|---|---|
| 400 | 형식 오류 (필드 누락, 범위 밖 값) |
| 404 | 대상 없음 (예: 스케일이 없는 사용자) |
| 422 | 형식은 맞지만 처리 불가 (예: 스케일 학습 불가) |

## 한눈에 보기

| # | 호출하는 쪽 → 받는 쪽 | API | stub 응답 |
|---|---|---|---|
| 1 | auth → scale | `POST /internal/scales/{user_id}/fit` | `a=1, b=0` |
| 2 | appointment → scale | `POST /internal/common-level` | 입력 평균을 반올림해 모두에게 같은 값 |
| 3 | appointment → notify-photo | `POST /internal/notify` | 저장·발송 없이 `sent: 0` |
| 4 | notify-photo → scale | `POST /internal/scales/{user_id}/feedback` | offset 0 그대로 |

---

## 1. 스케일 학습 · auth → scale

`POST /internal/scales/{user_id}/fit`

온보딩 평가를 저장(덮어쓰기)한 직후 호출해요. 기존 스케일이 있으면 덮어써요.

요청 (`ref_level`은 기준 착장의 기준 레벨, `score`는 사용자가 매긴 점수):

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

응답 `200`:

```json
{ "user_id": 42, "a": 0.8, "b": 0.0, "feedback_offset": 0.0, "updated_at": "2026-11-12T17:20:00+09:00" }
```

응답 `422` (점수가 전부 같아서 학습 불가 등, 처리 방식은 Issue에서 확정):

```json
{ "error": { "code": "SCALE_NOT_FITTABLE", "message": "all scores are identical" } }
```

auth는 422를 받으면 앱에 재평가를 요청해요.

---

## 2. 공통 레벨 계산 · appointment → scale

`POST /internal/common-level`

참여자 전원이 제출하면 호출해요. scale은 DB에 쓰지 않고 계산 결과만 돌려줘요. 저장은 appointment가 해요.

요청:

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

응답 `200` (`result_level`은 각자 자기 스케일로 되돌린 값이라 사람마다 다를 수 있어요):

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

응답 `404` (스케일이 없는 참여자, 즉 온보딩을 안 한 사용자가 있을 때):

```json
{ "error": { "code": "SCALE_NOT_FOUND", "message": "user 63 has no scale" } }
```

---

## 3. 알림 발송 · appointment → notify-photo

`POST /internal/notify`

`notifications`에 저장하고, 등록된 기기 토큰으로 FCM 푸시를 보내요. 알림 설정(확장)이 꺼진 사용자는 저장만 하고 푸시는 보내지 않아요.

`type`: `submitted`(입력 완료) · `result`(결과) · `feedback_request`(피드백 요청) · `invite`(확장)

요청:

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

응답 `200`:

```json
{ "saved": 3, "sent": 2, "failed_tokens": [] }
```

`sent`가 `saved`보다 작은 건 정상이에요 (토큰이 없거나 알림을 끈 사용자). 만료된 토큰은 notify-photo가 `device_tokens`에서 지워요.

---

## 4. 피드백 보정 · notify-photo → scale

`POST /internal/scales/{user_id}/feedback`

사용자가 07-B에서 피드백을 제출하면 저장한 뒤 호출해요. `answer`는 "상대들(그룹 전체)이 나보다…"의 답이에요.

`answer`: `more`(더 꾸몄어) · `similar`(비슷해) · `less`(덜 꾸몄어)

요청:

```json
{ "appointment_id": 7, "answer": "more" }
```

응답 `200`:

```json
{ "user_id": 42, "feedback_offset": 0.2, "updated_at": "2026-11-13T09:05:00+09:00" }
```

같은 약속의 피드백이 다시 오면 중복으로 반영하지 않도록 `appointment_id`로 구분해요 (`409 FEEDBACK_ALREADY_APPLIED`).

---

## 변경 이력

| 날짜 | 변경 | 작성 |
|---|---|---|
| 2026-11-12 | 초안 | 손의권 |
