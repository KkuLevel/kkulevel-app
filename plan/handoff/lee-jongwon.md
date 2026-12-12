# Handoff · 이종원 (백엔드 · 알고리즘)

## 맡는 것

- **화면:** 없음
- **Kotlin 앱:** 프로젝트 뼈대 #184, 앱 CI #185, API 모델과 가짜 구현 #191, Flutter 정리 #223
- **서버 기능:** `scale` — 스케일 학습, 공통 레벨 계산, 피드백 보정
- **서버 뼈대:** Spring Boot 프로젝트 생성, `common/`(인증 필터, 에러 처리, 설정), 예시 API와 테스트 하나 (서버 컨벤션 §0)
- **DB:** 전체 스키마·마이그레이션, 시드 데이터(`reference_outfits`, `level_labels`)
- **소유 테이블:** `user_scales`

## W10에 먼저 할 것

- [x] **Spring Boot 뼈대 PR** (다른 사람의 서버 작업이 여기서 시작해요) (#13)
- [x] **DB 공용 여부와 테이블 소유 규칙 결정** (주도, 김준엽 동의). PostgreSQL 하나를 공용으로 쓰고 테이블마다 쓰기 담당 기능을 하나로 정했어요 (PLAN §5·§6, [`docs/auth-contract.md`](../../docs/auth-contract.md) §6)
- [x] 인증 방식 동의 (김준엽 주도, 세션으로 확정 #78), API 공통 규칙 동의 (손의권 주도)
- [x] PLAN §6 기준으로 스키마 SQL 작성 (`level_photos`의 UQ(user_id, level, slot), 모든 레벨 1~5 CHECK 포함). 테이블은 소유 기능이 각자 마이그레이션으로 만들고, 사용자 외래키는 V14로 한 번에 걸었어요 (#125)
- [x] 스키마와 시드를 Flyway 마이그레이션으로 넣기 (서버 컨벤션 §6) (#13, #43)
- [x] 시드: 기준 착장 (개수 확정 전에는 임시 데이터), 구간 문구 5개. 기준 착장 15장으로 교체 (#77)

## 알고리즘 (PLAN §7 현재안)

- 학습: 기준 착장의 (기준 레벨 x, 내 점수 y)로 `y = a·x + b` 최소제곱
- 공통 스케일로 변환: `x = (y − b − offset) / a`, 참여자 평균 → `common_score`
- 내 스케일로 되돌리기: `round(a·common_score + b + offset)`, 1~5로 잘라내기
- 피드백: "상대들이 더 꾸몄어" → offset 증가, "덜" → 감소

확정해서 PLAN §7과 `docs/policy.md` S-6·S-8·C-5·C-6·F-6에 반영했어요 (#55, #56).

- [x] **a ≤ 0 또는 a가 매우 작을 때** (모든 착장에 같은 점수 등): 422를 내서 재평가를 요청할지, 기본값(a=1, b=0)을 쓸지
- [x] **반올림·범위 처리:** 1~5를 벗어날 때 잘라낼지, 반올림 방식
- [x] **피드백 보정량:** 한 번에 움직이는 양, 최대 폭, "비슷"일 때 처리

## 다른 기능이 호출하는 메서드 (제안)

HTTP API가 아니라 `ScaleService`의 공개 메서드예요. 입력·결과 예시는 [`docs/internal-api.md`](../../docs/internal-api.md)에 있어요.

| 메서드 | 호출하는 쪽 | 설명 |
|---|---|---|
| `ScaleService.fit(userId, pairs)` | onboarding | `{pairs: [{ref_level, score}]}` → `{a, b}` 저장. 학습 불가면 `SCALE_NOT_FITTABLE`(422) |
| `ScaleService.computeCommonLevel(participants)` | appointment | `{participants: [{user_id, level}]}` → `{common_score, results: [{user_id, result_level}]}` |
| `ScaleService.applyFeedback(userId, appointmentId, answer)` | feedback | `{answer: "more" \| "similar" \| "less"}` → offset 갱신 |
| `GET /scale/me` (외부 API) | 앱 02-9 | 02-9 요약용 (예: 기준 착장보다 평균 몇 점 낮게 매겼는지). 필요 없으면 생략 |

## 같이 정할 Issue

- DB 공용 여부와 테이블 소유 규칙 (김준엽) — W10
- PLAN §9 #1 미제출자가 있을 때 결과 처리 (최서준)
- PLAN §9 #2 a=0, 범위, 보정량 (본인)
- PLAN §9 #3 다른 사람 레벨 비공개를 어디서 막을지 (최서준)
- PLAN §9 #4 예약 알림 스케줄러 담당 (손의권)
- `docs/internal-api.md` 세부 규칙 (손의권) — 나중에
- PLAN §9 #6 기준 착장 개수와 선정 (전원)

## 완료 기준

- [x] 기준이 일부러 다른 가짜 사용자 3명(후하게/박하게/중간)으로 같은 착장을 입력했을 때, 결과 숫자가 기대대로 나오는 단위 테스트 (`ScaleFitterTest`, `CommonLevelCalculatorTest`)
- [x] 이상 응답(전부 같은 점수)에서 서버가 죽지 않고 정해진 방식으로 처리됨 (`SCALE_NOT_FITTABLE` 422, 기존 스케일 유지)
- [x] 피드백을 여러 번 줘도 offset이 최대 폭을 넘지 않음 (`FeedbackAnswerTest`)
