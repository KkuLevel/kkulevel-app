# kkulevel-app

**꾸레벨 (KkuLevel)** — 만나는 사람끼리 꾸밈 정도를 맞춰 주는 앱

Team KOREA · 중앙대학교 모바일 앱 개발 (Application Development for Mobile Computer) 2026-2 텀 프로젝트

- 디자인(Figma 와이어프레임): [Mobile_App](https://www.figma.com/design/M8XrpgRLuNgH5b2jfSDC5U/Mobile_App)
- 기획안: [plan/PLAN.md](plan/PLAN.md) · 담당별 handoff: [plan/handoff/](plan/handoff/)

## R&R

| 이름 | 역할 | 담당 | 기술·경험 |
|---|---|---|---|
| 김준엽 | 인증 · DevOps | 로그인·회원가입, 기준 착장 평가(온보딩), 마이페이지 | Spring Security, OAuth 2.0(OIDC), Docker, GitHub Actions |
| 최서준 | 약속 · 결과 | 약속 생성·초대, 레벨 입력, 결과 화면 | Kotlin, Jetpack Compose, Retrofit |
| 이종원 | 백엔드 · 알고리즘 | DB 스키마, 스케일 학습과 공통 레벨 계산 | Spring Boot, Spring Data JPA, PostgreSQL |
| 손의권 | 알림 · 피드백 · 사진 | 푸시 알림, 약속 후 피드백 보정, 레벨 사진 관리 | Supabase, PostgreSQL, Next.js, Python |

## 핵심 로직

사람마다 꾸밈 레벨 기준이 다르므로, 각자의 선택 레벨을 **공통 스케일**로 바꿔 계산한 뒤 다시 **각자의 스케일**로 돌려서 보여 준다. 공통 스케일 숫자는 내부 계산에만 쓰고 화면에는 표시하지 않는다.

**개인 변환식:** `내 점수 = a × 기준 레벨 + b` (점수·레벨은 모두 1~5)

1. **스케일 학습:** 기준 착장의 (기준 레벨, 내 점수) 쌍으로 수축 최소제곱 회귀(λ = 5)해 a, b를 구한다. 전부 같은 점수 등 이상 응답이면 재평가를 요청한다.
2. **공통 레벨 계산:** 각자의 선택 레벨을 공통 스케일로 바꾼 뒤 평균한 값이 공통 레벨이다. 공통 레벨을 각자의 스케일로 되돌린 결과 레벨을 1~5 범위로 표시한다. 결과는 참여자 전원이 제출하면 나온다.
3. **피드백 보정:** "상대들이 나보다 더 꾸몄어" 같은 피드백이 들어오면 피드백 보정값(`feedback_offset`)을 조금씩 조정한다. 한 번에 움직이는 양과 최대 폭은 제한한다.

> 보정량 등 세부 수치는 구현 중 확정

## 범위

**MVP (12/08 데모)**
- 이메일 로그인·회원가입
- 기준 착장 평가 (온보딩)
- 초대 코드로 약속 입장
- 약속 생성·수정·취소, 초대
- 레벨 입력과 결과
- 약속 후 피드백 보정
- 레벨 사진 관리 (레벨당 최대 3장)
- 푸시 알림

**확장 (시간이 남으면)**
- 소셜 로그인
- 친구 기능 (친구 코드, 친구 목록)
- 알림 목록, 설정
- 링크로 비회원 응답
- 그룹 레벨 분포 표시
- 장소·상황별 보정

## 일정

| 주차 | 기간 | 목표 | 작업 |
|---|---|---|---|
| W10 | 11/09 ~ | 설계 확정 | DB 스키마, 기준 착장·설문, 프로젝트 세팅 |
| W11 | 11/16 ~ | 사용자 | 로그인·가입, 기준 착장 평가, 친구 기능 |
| W12 | 11/23 ~ | 약속 | 약속 CRUD·초대, 레벨 입력, 사진 CRUD |
| W13 | 11/30 ~ | 핵심 로직 | 공통 레벨 계산, 결과 화면, 푸시·피드백 |
| W14 / W15 | 12/08 | 데모 | Demonstration |

## 기술 스택

| 구분 | 기술 |
|---|---|
| 클라이언트 | Kotlin, Jetpack Compose (Android) |
| 백엔드 | Spring Boot 앱 하나(담당은 기능 패키지로 구분)를 GCP VM 1대에서 실행 · PostgreSQL |
| 푸시 알림 | Firebase Cloud Messaging (FCM) |
| 협업 | GitHub, Figma |

## 협업 규칙

Issue #5에서 정한 규칙이다. private repo + 무료 플랜이라 브랜치 보호를 쓸 수 없어서, 아래는 모두 약속으로 지킨다.

### 결정 방식

- 구조, 기술 스택, 공통 규칙처럼 여러 사람에게 영향이 가는 변경은 먼저 라벨 `decision` Issue로 올리고, 영향을 받는 사람을 모두 assignee로 지정한다.
- assignee 전원이 👍를 누르거나 정기 회의에서 합의하면 확정이다.
- Issue를 올린 뒤 48시간 동안 반대나 수정 의견이 없으면 동의한 것으로 본다. 본문을 크게 고치면 그 시점부터 다시 48시간이다.
- 확정되면 Issue를 올린 사람이 결론을 댓글로 남기고 닫는다.
- 주 1회 정기 회의를 한다.

### 브랜치 (git flow)

| 브랜치 | 용도 | 만드는 곳 → 병합하는 곳 |
|---|---|---|
| `main` | 데모 버전 | `release/*`, `hotfix/*`만 병합 |
| `dev` | 개발 통합, VM 배포 (기본 브랜치) | `feature/*` 병합 |
| `feature/<이슈번호>-<영역>-<내용>` | 기능 개발 | dev → dev |
| `release/<버전>` | 데모 전 마무리 | dev → main, dev |
| `hotfix/<이슈번호>-<내용>` | 긴급 수정 | main → main, dev |

- 예: `feature/12-scale-fit-api`, `feature/15-app-login`
- Issue 없이 브랜치를 만들지 않는다.
- `dev`에 병합돼도 자동으로 배포하지 않는다. VM 배포는 Actions의 Deploy를 `dev`로 실행해서 한다 ([`infra/README.md`](infra/README.md)). `main`은 데모에 쓸 버전만 담는다.
- 데모(12/08) 전 `release/1.0`을 12/05에 만들고, 그 뒤로는 버그 수정만 넣는다.

영역은 아래 중 하나를 쓴다. 브랜치 이름, 커밋 메시지, Issue 제목에 같은 이름을 쓴다.

| 영역 | 언제 |
|---|---|
| `app` | 앱 코드(`android-app/`). 화면이 무엇이든 `app` |
| `auth`, `onboarding`, `appointment`, `scale`, `feedback`, `photo`, `notify` | 서버의 해당 기능 패키지 |
| `server` | 서버 공통 코드와 뼈대, 여러 기능에 걸친 서버 작업 |
| `infra` | CI, 배포, repo 설정 |
| `docs` | 문서만 고칠 때 |

### 커밋 메시지

- 형식: `<type>(<영역>): 내용 (#이슈번호)`
- 예: `feat(scale): 최소제곱 회귀 추가 (#12)`
- type: `feat`, `fix`, `refactor`, `docs`, `test`, `ci`, `chore`
- 커밋이 `dev`에 그대로 남으므로, 커밋 하나는 설명할 수 있는 변경 하나로 만든다.
- PR 제목은 같은 형식에서 첫 글자를 대문자로 쓰고 이슈 번호는 뺀다. 예: `Feat(scale): 최소제곱 회귀 추가`. Issue는 본문의 `Closes #번호`로 연결한다.

### PR과 병합

- **1명 이상의 승인**을 받은 뒤 작성자가 병합한다. 승인 없이 병합하지 않는다.
- 리뷰 요청을 받으면 24시간 안에 본다. 어려우면 댓글로 알려서 다른 사람이 볼 수 있게 한다.
- 리뷰어 지정
  - 다른 사람이 호출하는 API·Service 메서드나 스키마를 바꾸는 PR은 호출하는 쪽 담당자
  - `android-app/`의 `core/`, `navigation/`(`app/src/main/java/com/kkulevel/kkulevel/` 아래) 변경은 손의권
- 모든 병합은 **merge commit**을 쓴다. squash와 rebase 병합은 쓰지 않는다.
- 병합된 브랜치는 삭제한다.
- PR 하나에는 영역 하나만 담는다. API 변경과 그에 맞춘 앱 수정은 예외다.
- PR 본문에 `Closes #번호`를 적는다. `dev`가 기본 브랜치라서 `dev`에 병합되면 Issue가 자동으로 닫힌다.

### Issue

- 작업·버그·결정할 것은 Issue로 남긴다. 제목은 `[영역] 내용`이고, 여러 영역에 걸치면 `[공통]`을 쓴다. 예: `[scale] 미제출자 결과 처리`, `[photo] 썸네일 규칙`
- 내가 할 일이면 나를 assignee로 지정한다. 다른 사람에게 assign할 때는 댓글로 상대의 확인을 받는다.
- Issue를 만들 때 템플릿(작업, 버그, 문서, 결정)을 고른다. 본문 형식은 권장 사항이고, 맞지 않으면 빈 Issue로 써도 된다.

### 문서 위치

- 영역 전용 문서는 그 영역 안에 둔다. 앱은 [`android-app/docs/`](android-app/docs/), 서버는 `server/docs/`.
  - 앱을 빌드·실행하는 법은 [`android-app/README.md`](android-app/README.md)를 본다. `android-app/`에서 `./gradlew assembleDebug`로 빌드하고, PR 전에 `./gradlew lint testDebugUnitTest assembleDebug`를 통과시킨다.
  - 서버를 내 PC에서 띄우는 법은 [`server/docs/conventions.md`](server/docs/conventions.md) "실행과 검사", DB(PostgreSQL)는 [`server/docs/database.md`](server/docs/database.md)를 본다. DB는 각자 설치하지 않고 `server/compose.local.yml`로 띄운다.
  - VM 배포(Compose, Caddy, 비밀값)는 [`infra/README.md`](infra/README.md)를 본다.
- 루트 [`docs/`](docs/)에는 영역 사이의 공통 문서만 둔다.
