# Handoff · 최서준 (약속 · 결과)

## 맡는 것

- **화면 (Kotlin 앱):** 03 홈, 04 약속 생성, 04-B 초대 수락, 05 레벨 입력, 05-B 제출 후 대기, 06 결과, 10 약속 상세
- **서버 기능:** `appointment` — 약속 CRUD, 초대 코드 입장, 레벨 제출, 결과 계산 트리거
- **소유 테이블:** `appointments`, `appointment_participants`

## 화면별 요구사항

| 화면 | 핵심 동작 |
|---|---|
| 03 | 내 약속 카드 목록. 상태는 3가지: 결과 나옴 / 입력 대기(내 입력 필요) / 입력 대기(다른 사람 기다림). 카드를 탭하면 결과가 나온 약속은 06, 아니면 05로 이동. 피드백 안 남긴 지난 약속이 있으면 상단 배너 → 07-B. 약속이 없으면 빈 상태와 [첫 약속 만들기] |
| 04 | 필수: 약속 이름, 날짜·시간 (장소는 선택). MVP는 참여자를 고르지 않고, 생성 후 **초대 코드를 보여 주고 공유**. 생성하면 바로 05로 이동. Figma의 [친구 코드] 탭과 참여자 선택은 확장 범위 |
| 04-B | 코드를 입력하거나 링크로 진입 → 약속 미리보기 → [참여] → 05, [거절] → 홈 |
| 05 | 슬라이더 1~5. 슬라이더 값에 맞춰 내 Lv N 사진을 보여 주고, 없으면 그 레벨의 기준 착장을 보여 줌. 참여자 현황은 **제출 여부만** 표시 |
| 05-B | 제출 후 대기. 결과가 나오기 전까지 [레벨 수정하기] 가능 |
| 06 | 내 스케일 결과 레벨, 참여 인원수, 그 레벨의 내 사진(없으면 기준 착장 + [내 사진 등록하기] → 08-C). **다른 사람 점수는 표시하지 않음** |
| 10 | 약속 정보, 내 선택만 표시. [수정]·[약속 취소]는 만든 사람에게만 보임 |

## API

처음 제안한 표에 구현하면서 바뀐 것을 반영했어요. 실제 요청·응답 형식은 서버를 띄운 뒤 Swagger UI(`/swagger-ui.html`)에서 봐요 (서버 컨벤션 §0).

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/appointments` | `{title, starts_at, place?}` → `{id, invite_code, ...}`. 만든 사람도 참여자로 등록 |
| GET | `/appointments` | 내 약속 목록. 항목마다 `status`, `my_submitted`, `submitted_count`, `participant_count` |
| GET | `/appointments/{id}` | 상세. `my_level`만 포함하고 다른 사람 `selected_level`은 넣지 않음 |
| PATCH | `/appointments/{id}` | 만든 사람만. 이름·일시·장소 수정 |
| POST | `/appointments/{id}/cancel` | 만든 사람만. `status = cancelled` |
| GET | `/appointments/invites/{invite_code}` | 04-B 미리보기 (이름, 일시, 장소, 상태, 인원수, 내 응답). 만든 사람 닉네임은 users 테이블이 생기기 전에 만들어서 넣지 않았고, 04-B 화면에도 없어요 |
| POST | `/appointments/join` | `{invite_code}` → 참여자로 추가 |
| POST | `/appointments/{id}/decline` | 거절 |
| PUT | `/appointments/{id}/my-level` | `{level}` 제출·수정. 결과가 나온 뒤에는 409 |
| POST | `/appointments/{id}/close` | 만든 사람만. 제출한 사람만으로 결과를 내요 (C-2, #82) |
| GET | `/appointments/{id}/result` | `{result_level, participant_count}` (내 것만) |

### 결과 계산 흐름

1. 처음 제출할 때 다른 참여자에게 "입력 완료(2/3)" 알림 → `NotifyService.send(...)`. 수정할 때는 다시 보내지 않아요
2. **참여 중인 사람이 2명 이상이고 모두 제출**하면 `ScaleService.computeCommonLevel(...)` 호출 → `{common_score, results: [{user_id, result_level}]}`. 스케일이 없는 참여자가 있으면 계산하지 않고 `collecting`으로 둬요 (C-10·C-11)
3. `appointments.common_score`, `status = resulted`, 참여자별 `result_level` 저장
4. `NotifyService.send(...)`로 참여자 전원에게 결과 푸시

미제출자가 있으면 만든 사람이 10에서 결과를 내고, 제출한 사람만으로 계산해요 (C-2, #36). 구현은 #80(전원 제출)·#82(결과 내기, #127로 dev 반영)예요.

## 정할 것

| 언제 | 내용 | 같이 정할 사람 | 결과 |
|---|---|---|---|
| W10 | 인증 방식 동의 (세션으로 확정, #78) | 김준엽 (주도) | 세션 (#78) |
| W10 | API 공통 규칙 동의 (PLAN §5) | 손의권 (주도) | 동의 ([서버 컨벤션](../../server/docs/conventions.md) §3) |
| 구현 전 | 미제출자가 있을 때 결과 처리 (PLAN §9 #1) | 이종원 | 만든 사람이 결과를 내면 제출자만 계산 (C-2, #36·#75) |
| 구현 전 | 다른 참여자 레벨 비공개를 어디서 막을지 (PLAN §9 #3) | 이종원 | 응답 DTO에 필드를 두지 않음 (A-8, 서버 컨벤션 §5, #52) |
| 나중에 | appointment API 경로·필드, `/feedback/pending`용 약속 조회 방식 | 손의권 | API는 #52·#80·#82, 조회는 `findPastAppointments`·`findFeedbackTargets` (#20, #62) |
| 팀 전체 | 기준 착장 개수와 선정 (PLAN §9 #6) | 전원 | 레벨마다 3장, 모두 15장 (S-3, #37·#77) |
| 구현 중 | 스케일이 없는 사용자, 결과 최소 인원, 계산 실패 처리 | 이종원 | 생성·입장 `SCALE_REQUIRED`, 2명 이상, 실패 시 `collecting` 유지 (C-9~C-11, #17) |
| 구현 중 | 약속이 `done`이 되는 시점 | 이종원, 손의권 | MVP에서는 `done`으로 바꾸지 않음 (A-6, #139) |
| 구현 중 | 05·06에서 내 사진이 없을 때 보여 줄 기준 착장 (P-4) | 김준엽, 이종원 | 정하는 중 (#161) |

## 비공개 규칙 (중요)

`selected_level`은 **어떤 API 응답에도 본인 것 외에는 포함하지 않아요**. 목록, 상세, 결과 모두 해당돼요. 완료 기준에 테스트를 꼭 넣어 주세요.

## 맞물리는 사람

- **이종원:** 공통 레벨 계산 메서드의 입력·결과 형식, 미제출자 처리 방식
- **손의권:** `NotifyService.send` 호출 형식, 03 배너용 "피드백 안 남긴 약속" 조회(`GET /feedback/pending`), 05·06에 띄울 레벨 사진 조회(`GET /photos?level=N`)
- **김준엽:** 인증(세션), 02-9 → 04-B로 넘어가는 흐름 (초대 코드를 가입 과정 동안 보관)

## 완료 기준

- [x] 계정 3개로 약속 생성 → 코드로 입장 → 전원 제출 → 결과가 각자 다른 스케일로 표시됨 (`AppointmentFlowTest` #143: 셋이 모두 3을 골라 결과 2·3·4, 06 화면 #60)
- [x] 다른 참여자의 `selected_level`이 어떤 응답에도 나오지 않음 (테스트 코드 포함) (`AppointmentControllerTest`의 비공개 테스트 #52, 흐름 테스트의 참여자 필드 확인 #143)
- [x] 만든 사람이 아니면 수정·취소 불가 (403) (#52, 결과 내기도 403 #82)
- [x] 결과가 나온 뒤 레벨 수정 불가 (409 `APPOINTMENT_NOT_COLLECTING`, #52)
