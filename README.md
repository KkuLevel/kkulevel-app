![KkuLevel: everyone picks a level, and the app finds the one that fits the group](docs/images/hero.png)

# KkuLevel · 꾸레벨

KkuLevel is an Android app that helps friends agree on how dressed up to be before they meet. Everyone picks a level from 1 to 5. The app learns what each level means to each person, works out one level for the meetup, and shows it to each person on their own scale.

Team KOREA built it as the term project for Mobile App Development (Application Development for Mobile Computer) at Chung-Ang University, Fall 2026.

[How the shared level works](#how-the-shared-level-works) · [Tech stack](#tech-stack) · [Run the server](#run-the-server) · [Run the app](#run-the-app) · [Tests](#tests) · [Team](#team)

## "Dress up a little"

Ask five friends what "dress up a little" means and you get five different outfits. One shows up in jeans, another in a blazer, and nobody planned it that way.

When you sign up, you rate a set of reference outfits from 1 to 5. KkuLevel fits your personal scale from those ratings, so it knows that your 3 might be someone else's 4.

Create a meetup and share the invite code. Each person picks the level they have in mind on a slider that shows their own photos for each level. Nobody sees anyone else's pick. Once everyone has submitted, each person sees the level to aim for, written in their own terms.

After the meetup, the app asks whether the others dressed up more or less than you. Your answer nudges your scale for the next meetup.

The app also has email, Google, and Kakao sign-in, up to three photos per level, friends you add by friend code, and push notifications with a notification list and settings.

## How the shared level works

Each person has a personal conversion: `your score = a × reference level + b`, where both values run from 1 to 5. The common scale is used only for calculation. The app never shows it.

1. **Learn the scale.** The server fits `a` and `b` from the onboarding ratings with shrinkage least squares (λ = 5). If every rating is the same, the app asks the person to rate again.
2. **Combine the picks.** Each pick is converted to the common scale, and the average becomes the meetup's level. That level is converted back to each person's scale and clamped to 1–5. The result appears when everyone has submitted. The creator can also close the meetup early once at least two people have submitted.
3. **Adjust with feedback.** Each "they dressed up more" or "less" answer moves the person's feedback offset by 0.2, up to ±1.0 in total.

| Request | Result |
| --- | --- |
| `PUT /onboarding/ratings` | Submit reference outfit ratings and fit the personal scale. |
| `POST /appointments` | Create a meetup and get its invite code. |
| `POST /appointments/join` | Join a meetup with an invite code. |
| `PUT /appointments/{id}/my-level` | Submit or change your level for the meetup. |
| `POST /appointments/{id}/close` | Close the meetup early with the levels submitted so far. Creator only. |
| `GET /appointments/{id}/result` | Get the shared level on your own scale. |
| `POST /feedback` | Tell the app whether the others dressed up more or less than you. |

With the server running, the full API reference is at `http://localhost:8080/swagger-ui.html`. See also the [database diagram](docs/erd.md) and the [SQL migrations](server/src/main/resources/db/migration).

## Tech stack

### Android app

| Area | Technology | Role |
| --- | --- | --- |
| App | Kotlin 2.4.21, Android Gradle Plugin 9.5.3 | Single-module app for Android 8.0 and later. Minimum API 26, compile and target API 37. |
| UI | Jetpack Compose (BOM 2026.09.00), Material 3, Navigation Compose 2.10.2 | Screens, shared controls, and navigation. |
| Structure | Hilt 2.61, Kotlin coroutines 1.11.0 | Dependency injection and background work in ViewModels. |
| Networking | Retrofit 3.0.0, OkHttp 5.5.1, Kotlin serialization 1.13.0, Coil 3.6.3 | Call the API and load photos with the user's session token. |
| Sign-in | Kakao SDK 2.26.0, Credential Manager with Google ID | Get an ID token from Kakao or Google and exchange it for a session. |
| Storage | DataStore 1.3.0, Tink 1.24.0 | Keep the session token encrypted on the device. |
| Push | Firebase Cloud Messaging (Firebase BOM 35.3.0) | Receive alerts when someone submits a level, when the result is ready, when it is time for feedback, and when a friend request arrives. |

See the [version catalog](android-app/gradle/libs.versions.toml).

### Server and infrastructure

| Area | Technology | Role |
| --- | --- | --- |
| Runtime | Kotlin 2.3.21, Java 21, Spring Boot 4.1.2 | One Spring Boot service, split into feature packages. |
| HTTP | Spring Web MVC, Bean Validation, springdoc OpenAPI 3.2.0 | Route and validate requests, and publish the API reference. |
| Persistence | Spring Data JPA, Flyway, PostgreSQL 18 | Apply SQL migrations and store users, meetups, scales, and photos metadata. |
| Authentication | Spring Security, Spring Session JDBC, Nimbus JWT, Bucket4j | Verify Kakao and Google ID tokens, keep sessions in PostgreSQL, and rate-limit sign-in. |
| Push | Firebase Admin SDK 9.11.0 | Send notifications through FCM. |
| Deployment | GCP Compute Engine, Docker Compose, Caddy, Artifact Registry, GitHub Actions | Build and scan the image in CI, then run it on one VM behind HTTPS. |

## Run the server

Start Docker first. Run these commands from `server/`.

```sh
cp .env.example .env
```

Set `JWT_SECRET` in `.env` to the output of `openssl rand -base64 32`. Without an FCM service account key, the server logs push notifications instead of sending them.

```sh
docker compose -f compose.local.yml up -d
./gradlew bootRun
```

The server listens on port `8080` and PostgreSQL on `5432`, both on localhost. Open `http://localhost:8080/swagger-ui.html` to check that it's up. The [server conventions](server/docs/conventions.md) and the [database guide](server/docs/database.md) cover the rest. Deploying to the VM is described in [`infra/README.md`](infra/README.md).

## Run the app

1. Open [`android-app/`](android-app/) in Android Studio with JDK 17 and Android SDK Platform 37.
2. Add `API_BASE_URL`, `KAKAO_NATIVE_APP_KEY`, and `GOOGLE_SERVER_CLIENT_ID` to `android-app/local.properties`. For a local server on an emulator, use `API_BASE_URL=http://10.0.2.2:8080`. Without the Kakao or Google key, the app still builds but that sign-in option doesn't work.
3. Run the `app` configuration on an Android 8.0 or newer device or emulator.
4. On Android 17, allow local network access once so the app can reach your computer.

```sh
adb shell pm grant com.kkulevel.kkulevel android.permission.ACCESS_LOCAL_NETWORK
```

Debug builds use sample data for photos and feedback by default. Add `USE_FAKE_DATA=false` to `local.properties` to use the server for everything. Sign-in always goes to the server. See the [app guide](android-app/README.md) for release builds and dependency lockfiles.

## Tests

Run each command from the directory in the first column.

| Directory | Command | Coverage |
| --- | --- | --- |
| `android-app/` | `./gradlew lint testDebugUnitTest assembleDebug` | Android lint, JUnit 4 unit tests, and a debug build. Run before every app pull request. |
| `android-app/` | `./gradlew connectedDebugAndroidTest` | Compose UI tests on a running emulator or connected device. |
| `server/` | `./gradlew check` | ktlint and JUnit 5 tests with Testcontainers PostgreSQL. Start Docker first. |

## Team

| Name | Role | Areas |
| --- | --- | --- |
| 김준엽 | Auth and DevOps | Sign-in and sign-up, reference outfit rating, my page |
| 최서준 | Meetups and results | Creating meetups and invites, level input, result screen |
| 이종원 | Backend and algorithm | Database schema, scale fitting, shared level calculation |
| 손의권 | Notifications, feedback, photos | Push notifications, post-meetup feedback, level photos |

## Project guides

The team keeps the detailed guides in Korean.

- [Project plan](plan/PLAN.md) and [Figma wireframes](https://www.figma.com/design/M8XrpgRLuNgH5b2jfSDC5U/Mobile_App)
- [App guide](android-app/README.md) and [app conventions](android-app/docs/conventions.md)
- [Server conventions](server/docs/conventions.md) and [database guide](server/docs/database.md)
- [Infrastructure and deployment](infra/README.md)
- [Collaboration rules](#협업-규칙) below

To report a bug, open an issue with the template and include the steps to reproduce, the expected and actual results, and the device and Android version.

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
