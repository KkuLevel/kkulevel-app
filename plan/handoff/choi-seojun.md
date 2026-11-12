# Handoff · 최서준 (약속 · 결과)

## 맡는 것

- **화면 (Flutter):** 03 홈, 04 약속 생성, 04-B 초대 수락, 05 레벨 입력, 05-B 제출 후 대기, 06 결과, 10 약속 상세
- **서비스:** `appointment` — 약속 CRUD, 초대 코드 입장, 레벨 제출, 결과 계산 트리거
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

## API (제안)

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/appointments` | `{title, starts_at, place?}` → `{id, invite_code, ...}`. 만든 사람도 참여자로 등록 |
| GET | `/appointments` | 내 약속 목록. 항목마다 `status`, `my_submitted`, `submitted_count`, `participant_count` |
| GET | `/appointments/{id}` | 상세. `my_level`만 포함하고 다른 사람 `selected_level`은 넣지 않음 |
| PATCH | `/appointments/{id}` | 만든 사람만. 이름·일시·장소 수정 |
| POST | `/appointments/{id}/cancel` | 만든 사람만. `status = cancelled` |
| GET | `/appointments/invites/{invite_code}` | 04-B 미리보기 (이름, 일시, 만든 사람 닉네임, 인원수) |
| POST | `/appointments/join` | `{invite_code}` → 참여자로 추가 |
| POST | `/appointments/{id}/decline` | 거절 |
| PUT | `/appointments/{id}/my-level` | `{level}` 제출·수정. 결과가 나온 뒤에는 409 |
| GET | `/appointments/{id}/result` | `{result_level, participant_count}` (내 것만) |

### 결과 계산 흐름

1. 제출을 받을 때마다 다른 참여자에게 "입력 완료(2/3)" 알림 → notify-photo `POST /internal/notify`
2. **참여 중인 전원이 제출**하면 scale `POST /internal/common-level` 호출 → `{common_score, results: [{user_id, result_level}]}`
3. `appointments.common_score`, `status = resulted`, 참여자별 `result_level` 저장
4. notify-photo `POST /internal/notify`로 참여자 전원에게 결과 푸시

미제출자가 있을 때의 처리는 PLAN §9 Issue 1에서 이종원과 정해요.

## 정할 것

| 언제 | 내용 | 같이 정할 사람 |
|---|---|---|
| W10 | JWT 인증 방식 동의 | 김준엽 (주도) |
| W10 | API 공통 규칙 동의 (PLAN §5) | 손의권 (주도) |
| 구현 전 | 미제출자가 있을 때 결과 처리 (PLAN §9 #1) | 이종원 |
| 구현 전 | 다른 참여자 레벨 비공개를 어디서 막을지 (PLAN §9 #3) | 이종원 |
| 나중에 | appointment API 경로·필드, `/feedback/pending`용 약속 조회 방식 | 손의권 |
| 팀 전체 | 기준 착장 개수와 선정 (PLAN §9 #6) | 전원 |

## 비공개 규칙 (중요)

`selected_level`은 **어떤 API 응답에도 본인 것 외에는 포함하지 않아요**. 목록, 상세, 결과 모두 해당돼요. 완료 기준에 테스트를 꼭 넣어 주세요.

## 맞물리는 사람

- **이종원:** 공통 레벨 계산 API 요청·응답 형식, 미제출자 처리 방식
- **손의권:** `/internal/notify` 호출 형식, 03 배너용 "피드백 안 남긴 약속" 조회(`GET /feedback/pending`), 05·06에 띄울 레벨 사진 조회(`GET /photos?level=N`)
- **김준엽:** JWT 검증, 02-9 → 04-B로 넘어가는 흐름 (초대 코드를 가입 과정 동안 보관)

## 완료 기준

- [ ] 계정 3개로 약속 생성 → 코드로 입장 → 전원 제출 → 결과가 각자 다른 스케일로 표시됨
- [ ] 다른 참여자의 `selected_level`이 어떤 응답에도 나오지 않음 (테스트 코드 포함)
- [ ] 만든 사람이 아니면 수정·취소 불가 (403)
- [ ] 결과가 나온 뒤 레벨 수정 불가
