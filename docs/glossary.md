# 용어집

> 문서, Issue, PR, 화면 문구에서 같은 값은 이 표의 이름으로 불러요. 코드에서는 "코드에서 쓰는 이름" 칸의 이름을 써요.
> 새 용어가 생기거나 이름을 바꿀 때는 이 문서를 먼저 고치고, [`README.md`](../README.md)와 [`plan/PLAN.md`](../plan/PLAN.md)의 표기를 같이 맞춰요.
> 테이블은 [`erd.md`](./erd.md), 동작 규칙은 [`policy.md`](./policy.md)를 보세요.

코드 이름은 DB 컬럼을 `테이블.컬럼`으로, JSON 필드와 메서드를 이름 그대로 적었어요. JSON 필드는 `snake_case`이고 Kotlin 코드에서는 같은 이름을 `camelCase`로 써요 (`common_score` → `commonScore`).

## 레벨과 스케일

| 용어 | 뜻 | 코드에서 쓰는 이름 | 쓰지 않는 표기 |
|---|---|---|---|
| 레벨 | 꾸민 정도를 나타내는 1~5 정수. 숫자가 클수록 더 꾸민 것 | `level` | |
| 구간 설명 문구 | 레벨마다 하나씩 붙는 설명. 1은 "집 앞 편의점", 5는 "꾸꾸꾸꾸꾸" | `level_labels.label` | 구간 문구 |
| 기준 착장 | 시스템이 준비한 착장 사진. 모든 사용자가 같은 착장을 평가함 | `reference_outfits`, JSON `outfit_id` | |
| 기준 레벨 | 기준 착장마다 팀이 정해 둔 레벨. 공통 스케일의 눈금 | `reference_outfits.level`, JSON `ref_level` | 기준 점수 |
| 기준 착장 평가 | 사용자가 기준 착장마다 내 점수를 매기는 일. 화면 02 | `onboarding_ratings`, `PUT /onboarding/ratings` | 온보딩 평가 |
| 온보딩 | 가입 뒤 홈에 가기 전의 흐름. 안내(02-0), 기준 착장 평가(02), 완료 요약(02-9) | 기능 패키지 `onboarding` | |
| 재평가 | 기준 착장 평가를 처음부터 다시 하는 일. 내 점수와 내 스케일을 덮어씀 | | 기준 레벨 재평가 |
| 내 점수 | 기준 착장 평가에서 사용자가 착장 하나에 매긴 1~5 정수 | `onboarding_ratings.score`, JSON `score` | 온보딩 점수 |
| 내 스케일 | 사용자마다 다른 꾸밈 기준. a, b, 피드백 보정값으로 나타냄. 여러 사람을 함께 말할 때는 "각자의 스케일" | `user_scales` | 개인 스케일 |
| a, b | `내 점수 = a × 기준 레벨 + b`의 기울기와 절편. 실수 | `user_scales.a`, `user_scales.b` | |
| 스케일 학습 | 기준 레벨과 내 점수의 쌍으로 a와 b를 구하는 일 | `ScaleService.fit` | 스케일 계산, 스케일 변환 |
| 공통 스케일 | 서로 다른 내 스케일을 비교하려고 쓰는 하나의 축. 기준 레벨과 같은 눈금이고, 숫자를 화면에 보여 주지 않음 | | |
| 공통 레벨 | 참여자들의 선택 레벨을 공통 스케일로 바꿔 평균한 값. 실수 | `appointments.common_score`, JSON `common_score` | 합의값 |
| 공통 레벨 계산 | 선택 레벨들로 공통 레벨과 참여자별 결과 레벨을 구하는 일 | `ScaleService.computeCommonLevel` | 합의값 계산 |
| 선택 레벨 | 약속에서 참여자가 자기 기준으로 고른 레벨. 본인에게만 보임 | `appointment_participants.selected_level`, `computeCommonLevel` 입력의 `level` | 입력값, 고른 레벨 |
| 결과 레벨 | 공통 레벨을 내 스케일로 되돌린 1~5 정수. 같은 약속이어도 사람마다 다를 수 있음 | `appointment_participants.result_level`, JSON `result_level` | |

## 약속

| 용어 | 뜻 | 코드에서 쓰는 이름 | 쓰지 않는 표기 |
|---|---|---|---|
| 약속 | 여러 사람이 만나는 일정 하나. 레벨을 맞추는 단위 | `appointments`, JSON `appointment_id` | |
| 만든 사람 | 약속을 만든 사용자. 수정과 취소를 할 수 있음 | `appointments.creator_id` | |
| 참여자 | 약속에 들어온 사용자. 만든 사람도 참여자임 | `appointment_participants` | |
| 초대 코드 | 약속에 입장할 때 넣는 코드. 약속마다 하나 | `appointments.invite_code`, JSON `invite_code` | 약속 초대 코드 |
| 입장 | 초대 코드로 약속의 참여자가 되는 일 | `POST /appointments/join` | |
| 약속 상태 | 약속이 어느 단계인지. `collecting`(입력 받는 중), `resulted`(결과 나옴), `cancelled`(취소), `done`(끝남. MVP에서는 쓰지 않음, 정책서 A-6) | `appointments.status` | |
| 참여 상태 | 참여자가 약속에 참여하는지. `joined`(참여), `declined`(거절) | `appointment_participants.status` | |
| 제출 | 참여자가 선택 레벨을 서버에 내는 일 | `appointment_participants.submitted_at` | |
| 전원 제출 | 참여 중인 참여자가 모두 제출한 상태. 이때 결과를 계산함 | | |

## 친구

확장 범위(09 친구)예요. 규칙은 [정책서 §8](./policy.md#8-친구)에 있어요.

| 용어 | 뜻 | 코드에서 쓰는 이름 | 쓰지 않는 표기 |
|---|---|---|---|
| 친구 코드 | 사용자를 친구로 추가할 때 넣는 8자리 코드. 처음 조회할 때 만들어지고 초대 코드와 다른 값 | `users.friend_code`, JSON `friend_code` | |
| 친구 요청 | 친구 코드로 상대에게 보내는 요청. 상대가 수락해야 친구가 됨 | `friendships.status = pending`, JSON `request_id` | 친구 신청 |
| 친구 | 요청을 수락해서 서로의 친구 목록에 보이는 사이 | `friendships.status = accepted` | |
| 함께한 약속 수 | 나와 친구가 둘 다 참여한 약속 수. 취소된 약속은 세지 않음 | JSON `appointment_count` | |
| 차단 | 친구 관계와 요청을 지우고 상대가 다시 요청하지 못하게 하는 일 | `friendships.status = blocked`, `POST /friends/{user_id}/block` | |
| 차단 해제 | 내가 건 차단을 푸는 일. 친구로 돌아가지 않고 다시 요청할 수 있게 됨 | `DELETE /friends/{user_id}/block`, JSON `blocked_at` | |

## 피드백

| 용어 | 뜻 | 코드에서 쓰는 이름 | 쓰지 않는 표기 |
|---|---|---|---|
| 피드백 | 약속 뒤에 "상대들이 나보다" 더 꾸몄는지 고르는 답. `more`(더 꾸몄어), `similar`(비슷해), `less`(덜 꾸몄어) | `appointment_feedbacks.answer`, JSON `answer` | |
| 피드백 보정 | 피드백에 따라 피드백 보정값을 올리거나 내리는 일 | `ScaleService.applyFeedback` | |
| 피드백 보정값 | 피드백이 쌓여 내 스케일에 더해지는 값. 실수. a와 b는 피드백으로 바뀌지 않음 | `user_scales.feedback_offset`, JSON `feedback_offset` | offset, 보정값 |
| 보정량 | 피드백 한 번에 피드백 보정값이 움직이는 양 | | |

## 사진과 알림

| 용어 | 뜻 | 코드에서 쓰는 이름 | 쓰지 않는 표기 |
|---|---|---|---|
| 레벨 사진 | 사용자가 레벨마다 등록한 자기 착장 사진. 레벨당 최대 3장 | `level_photos` | 레벨별 사진, 레벨별 내 사진 |
| 슬롯 | 한 레벨 안에서 레벨 사진이 들어가는 칸. 1~3 | `level_photos.slot` | |
| 썸네일 | 목록에 쓰는 작은 레벨 사진 | `level_photos.thumb_path`, JSON `thumb_url` | |
| 기기 토큰 | 푸시를 보낼 기기를 가리키는 FCM 토큰 | `device_tokens.token` | |
| 알림 종류 | 알림이 무엇을 알리는지. 아래 표의 네 가지 | `notifications.type`, JSON `type` | |

| 알림 종류 | `type` 값 |
|---|---|
| 레벨 입력 완료 | `submitted` |
| 결과 | `result` |
| 피드백 요청 | `feedback_request` |
| 친구 요청 (확장) | `friend_request` |

## 개발

| 용어 | 뜻 | 코드에서 쓰는 이름 | 쓰지 않는 표기 |
|---|---|---|---|
| 기능 | 서버의 기능 패키지 하나. `auth`, `onboarding`, `appointment`, `scale`, `feedback`, `photo`, `notify` | `com.kkulevel.<기능>` | 서비스 |
| 소유 | 테이블에 쓰는 기능이 그 테이블을 소유함. 테이블마다 소유하는 기능은 하나 | | |
| 시드 데이터 | 마이그레이션으로 미리 넣어 두는 데이터. 기준 착장과 구간 설명 문구 | `reference_outfits`, `level_labels` | |
