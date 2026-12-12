# Handoff · 손의권 (알림 · 피드백 · 사진)

## 맡는 것

- **화면 (Kotlin 앱):** 04-C 알림 권한 요청, 07-A 피드백 푸시, 07-B 약속 후 피드백, 08-A 마이페이지, 08-B 레벨 사진 관리(시트), 08-C 사진 추가(출처 선택), 08-D 사진 등록(레벨 확인)
- **서버 기능:** `feedback`, `photo`, `notify` — 푸시 토큰, 알림 발송, 피드백, 레벨별 사진 (지금의 `server/` FastAPI 코드는 Spring Boot로 대체)
- **앱 디자인 시스템·공통 (다른 사람 화면 작업의 선행 조건):** 디자인 토큰 #188, `_Components` #192, 화면 틀·내용 요소 #194·#195, 화면 이동 #189, 네트워크·세션 #190, 인증 사진 #193, 푸시 #197. Flutter 앱의 초기 세팅은 W10에 끝냈어요(#4)
- **소유 테이블:** `device_tokens`, `notifications`, `appointment_feedbacks`, `level_photos` (확장: `notification_settings`)

## 화면별 요구사항

| 화면 | 핵심 동작 |
|---|---|
| 04-C | OS 권한 팝업 전에 이유를 먼저 설명(soft ask). 첫 약속을 만들거나 참여한 직후 1회. [알림 켜기] → OS 팝업 → 토큰 등록, [나중에] → 7일 뒤 다시 |
| 07-A | 약속 다음 날 오전 푸시. 탭하면 07-B로 바로 진입 |
| 07-B | "만나 보니, 상대들은 나보다…" 더/비슷/덜 중 하나. **그룹 전체를 한 번에 평가.** 상대에게 공개되지 않음 |
| 08-A | 프로필(닉네임·사진), 레벨 1~5별 사진 칸 (레벨당 최대 3칸), [기준 레벨 다시 매기기] → 02, 친구 코드 영역은 확장 범위라 숨김 |
| 08-B | 등록된 사진 탭 → 보기·교체·삭제·레벨 변경 |
| 08-C | 카메라 / 앨범 선택. 사진 권한은 처음 1회 OS 팝업 |
| 08-D | 레벨 확인 후 저장. 레벨에 3장이 다 차 있으면 교체할 칸을 고르게 함 |

## API (제안)

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/devices` | `{token, platform}` 등록·갱신. 다른 사용자의 토큰이면(같은 기기에서 계정 전환) 지금 사용자로 옮겨요. 204 |
| DELETE | `/devices` | 본문 `{token}`. 로그아웃 시 해제 (토큰을 지우기 전에 호출). 내 토큰만 지우고, 없어도 204. 토큰은 길고 `:`가 들어 있고 URL은 접근 로그에 남아서 경로에 넣지 않아요 |
| GET | `/photos` | 내 사진 전체 (`?level=N`으로 필터). `[{id, level, slot, image_url, thumb_url}]` |
| POST | `/photos` | multipart `{level, slot?, file}`. slot을 비우면 빈 칸에 넣고, 3장이 다 차 있으면 409 |
| PATCH | `/photos/{id}` | `{level?, slot?}` 레벨 이동 |
| PUT | `/photos/{id}/file` | 사진 교체 |
| DELETE | `/photos/{id}` | 삭제 |
| GET | `/feedback/pending` | 피드백을 안 남긴 지난 약속 목록 (03 홈 배너, 07-B 진입) |
| POST | `/feedback` | `{appointment_id, answer}` 저장 → `ScaleService.applyFeedback(userId, appointmentId, answer)` |
| — | `NotifyService.send(...)` | HTTP API가 아니라 다른 기능이 호출하는 메서드. `{user_ids, type, appointment_id, title, body}` → `notifications` 저장 + FCM 발송 |

`/feedback/pending`은 약속 데이터가 필요해요. `AppointmentService`에 "내가 참여한, 시작 시각이 지난 약속"을 돌려주는 메서드를 최서준에게 요청해요.

## 정할 것

| 언제 | 내용 | 같이 정할 사람 |
|---|---|---|
| W10 | **API 공통 규칙** (PLAN §5 초안: snake_case, 에러 형식, `Authorization` 헤더). 앱 API 클라이언트가 이 기준이라 주도해서 정함 | 전원 |
| W10 | 앱 상태 관리·패키지, 폴더 규칙, 라우트 이름 (당시 Flutter 기준. Kotlin 앱은 #183) | — |
| W10 | 인증 방식 동의 (세션으로 확정, #78) | 김준엽 (주도) |
| 구현 전 | 예약 알림 스케줄러 담당 (PLAN §9 #4) | 이종원 |
| 구현 전 | 사진 리사이즈·저장 규칙 (PLAN §9 #5) | — |
| 나중에 | `docs/internal-api.md` 세부 규칙 | 이종원 |
| 팀 전체 | 기준 착장 개수와 선정 (PLAN §9 #6) | 전원 |

## 먼저 확인할 것

1. **예약 알림 스케줄러 (PLAN §9 #4):** 피드백 요청은 "약속 다음 날 오전"처럼 시간에 맞춰 보내야 해요. 이종원과 담당을 정해요. 내가 맡으면 `notify` 안에 주기 작업(`@Scheduled`, 예: 10분마다 대상 약속 조회)을 두는 방식이에요.
2. **사진 저장 (PLAN §9 #5):** 업로드할 때 원본을 줄이고(예: 긴 변 1280px) 썸네일(예: 긴 변 320px)을 같이 만들어요. 원본과 썸네일 모두 JPEG로 저장해요 (JVM ImageIO에는 WebP 쓰기 기능이 없어요). 저장 경로는 `photos/{user_id}/{photo_id}.jpg`와 `_thumb.jpg`로 해요. 08-A 썸네일 15개는 thumb만 불러와요. 저장 위치는 VM 볼륨으로 시작해요. 사진 파일을 서버가 직접 내려줄지 웹 서버를 따로 둘지는 김준엽과 정해요.
3. **FCM:** Firebase 프로젝트 생성, Android·iOS 앱 등록, 서버 키를 env로 관리해요.

## 맞물리는 사람

- **최서준:** 결과·입력 완료 알림 호출(`NotifyService.send`), 05·06에서 쓰는 `GET /photos?level=N`, 03 배너용 `/feedback/pending`
- **이종원:** 피드백 보정 메서드(`ScaleService.applyFeedback`), 스케줄러 담당
- **김준엽:** 배포 환경의 사진 볼륨·FCM 키 위치, 프로필 사진 업로드 방식

## 완료 기준

- [ ] 실제 기기에서 결과 푸시가 오고, 탭하면 해당 화면으로 이동
- [ ] 레벨당 3장 제한이 서버에서 지켜짐 (4번째 업로드 409)
- [ ] 08-A가 썸네일만 불러옴
- [ ] 피드백을 저장하면 다음 약속 결과에 보정이 반영됨 (이종원 테스트와 연결)
- [ ] 피드백 요청 푸시가 약속 다음 날 자동 발송됨
