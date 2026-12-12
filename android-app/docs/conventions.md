# Android 앱 컨벤션

`android-app/`에서 화면을 만들 때 지킬 규칙이에요. 빌드·실행·키 넣기는 [`android-app/README.md`](../README.md)에 있어요.
기획은 [`plan/PLAN.md`](../../plan/PLAN.md), API 공통 규칙은 PLAN §5를 보세요.

## 0. 시작하기

| 항목 | 값 |
|---|---|
| 언어, UI | Kotlin, Jetpack Compose (Material 3) |
| 플랫폼 | Android (minSdk 26) |
| 주요 라이브러리 | Hilt(의존성 주입), Navigation Compose(라우팅), Retrofit·OkHttp(HTTP), kotlinx.serialization(JSON), Coil(이미지), DataStore·Tink(토큰 저장) |
| 버전 관리 | `gradle/libs.versions.toml`. 앱에 들어가는 의존성은 `app/gradle.lockfile`로 고정해요 |

PR을 올리기 전에 `android-app/`에서 아래가 통과해야 해요. CI(`.github/workflows/app-ci.yml`)가 `android-app/**` 변경마다 똑같이 돌려요.

```sh
./gradlew lint testDebugUnitTest assembleDebug
```

- debug 빌드는 서버 없이 가짜 데이터로 화면을 볼 수 있어요(`BuildConfig.USE_FAKE_DATA`).
- 에뮬레이터에서 `localhost`는 에뮬레이터 자기 자신이에요. 내 PC 서버는 `10.0.2.2`로 붙어요(debug 기본값). 실기기에서 PC 서버에 붙으려면 `adb reverse tcp:8080 tcp:8080`을 한 번 실행하고 `API_BASE_URL=http://localhost:8080`으로 넣어요.
- debug 빌드만 `http://`를 허용해요. 배포 서버는 HTTPS여야 해요.

## 1. 폴더 구조

코드는 `app/src/main/java/com/kkulevel/kkulevel/` 아래에 있어요.

```
├── KkuLevelApplication.kt, MainActivity.kt   # 앱 시작점. 건드릴 일 거의 없음
├── core/                                     # 앱 전체가 쓰는 기반
│   ├── network/                              #   Retrofit, OkHttp, 인증 헤더, 에러 변환
│   └── designsystem/                         #   테마, 디자인 토큰, 공통 컴포넌트
├── navigation/                               # 화면 경로와 NavHost
├── data/                                     # 저장소(Repository), 모델, 가짜 데이터
└── feature/<화면>/                           # 화면 하나. 그 화면의 Issue가 맡아요
    ├── <이름>UiState.kt                      #   화면이 그릴 값
    ├── <이름>ViewModel.kt                    #   상태를 StateFlow로 내보냄
    └── <이름>Screen.kt                       #   Route(상태 연결) + Screen(그리기)
```

규칙:

- **다른 `feature/` 폴더의 파일을 import하지 않아요.** 두 화면 이상이 쓰게 되면 UI는 `core/designsystem/`으로, 데이터는 `data/`로 옮겨요.
- 화면은 `data/`의 저장소를 ViewModel을 통해서만 써요. 화면(Composable)에서 Retrofit 인터페이스를 직접 부르지 않아요.
- `core/`, `navigation/`을 바꾸면 모두에게 영향이 가요. PR에 손의권을 리뷰어로 넣어요.
- 화면 파일이 길어지면(300줄 정도) 부분을 같은 폴더의 Composable로 나눠요.

## 2. 새 화면 추가하기

`feature/sample/`을 복사해서 시작해요. 폴더·파일·클래스 이름의 `Sample`을 새 이름으로 바꿔요.

1. `<이름>UiState.kt`: 화면이 그릴 값을 `data class`로 둬요.
2. `<이름>ViewModel.kt`: `@HiltViewModel`로 만들고, 저장소는 생성자에 받아요(Hilt가 넣어 줘요). 상태는 `StateFlow<UiState>`로 내보내고, 사용자 동작은 `onXxx()` 함수로 받아요.
3. `<이름>Screen.kt`: `<이름>Route`가 `hiltViewModel()`로 ViewModel을 받아 `collectAsStateWithLifecycle()`로 상태를 읽고, 상태와 콜백만 받아 그리는 `<이름>Screen`에 넘겨요. `<이름>Screen`에는 `@Preview`를 달아 ViewModel 없이 볼 수 있게 해요.
4. 테스트: `app/src/test/java/com/kkulevel/kkulevel/feature/<화면>/<이름>ViewModelTest.kt`에 ViewModel 테스트를 둬요.
5. `navigation/`의 NavHost에 경로를 등록해요(NavHost는 #189에서 만들어요). 경로 상수와 이동 방법은 `navigation/`에서 정하는 대로 따라요.

이동할 때는 문자열 경로를 직접 쓰지 말고 `navigation/`의 경로 정의를 써요. 이동 방식은 이렇게 나눠요.

| 상황 | 쓸 것 |
|---|---|
| 상세로 들어가기, 입력 화면 열기 | 위에 쌓기 (뒤로 가기 가능) |
| 로그인 완료 → 홈, 제출 완료 → 대기, 로그아웃 | 백스택을 비우고 이동 (뒤로 가기로 돌아오면 안 될 때) |
| 푸시 알림 탭 → 약속 화면 | 위에 쌓기 (`data.screen` → 화면 경로) |
| 푸시 알림 탭 → 친구 요청 | 탭 바에서 친구 탭을 누를 때처럼 탭 전환 (다른 탭의 화면은 저장했다가 복원) |

## 3. 공통 컴포넌트와 테마

> 테마·토큰은 #188, 공통 컴포넌트는 #192·#194에서 만들어요. 아래는 그때 지킬 규칙이에요.

색·글자·간격은 **직접 숫자를 쓰지 말고** `core/designsystem/`의 토큰을 써요. Figma 값을 그대로 옮겨 둔 거라서 디자인이 바뀌면 토큰만 고치면 돼요. 공통 컴포넌트(`KkuInput`, `KkuPrimaryButton`·`KkuSecondaryButton`, `KkuLevelSlider`, `KkuAppointmentCard`·`KkuStatusBadge`, 서버 사진 `KkuAuthenticatedPhoto`)도 같은 폴더에 둬요. 새로 만들기 전에 있는지 먼저 찾아봐요.

Figma에 없어서 임시로 정한 값(에러 색, 비활성 버튼, 탭 활성 색, 폰트 파일 등)은 `TODO(design)` 주석으로 표시해요. 디자인이 정해지면 그 값만 바꿔요.

## 4. API 호출

모든 HTTP 요청은 `core/network/`의 `KkuNetwork`(Retrofit·OkHttp 한 벌)를 거쳐요. 요청마다 `kkuApiCall { ... }`로 감싸서 호출해요. 공통 규칙(PLAN §5)은 여기서 처리해서 화면에서 신경 쓸 게 없어요.

| 규칙 | 네트워크 계층이 해 주는 것 |
|---|---|
| base URL | `KkuNetwork`에 넘긴 `BuildConfig.API_BASE_URL`을 앞에 붙임 |
| 인증 | `SessionInterceptor`가 저장된 토큰을 `Authorization: Bearer <token>`으로 자동 첨부. 이메일 로그인(`/auth/login`)·회원가입(`/auth/signup`)과 소셜 로그인(`/auth/oauth/**`)에는 붙이지 않음. `/auth/logout` 등 나머지 auth 요청에는 붙임 |
| 401 | 토큰을 붙인 요청이 401이면 `SessionStore.expire`가 토큰을 지우고, 세션이 비면 `MainActivity`가 `KkuRoute.Login`으로 보냄. 이메일·소셜 로그인 및 회원가입 실패(공개 인증 경로의 401)는 기기에 예전 토큰이 남아 있어도 그대로 에러로 줌 |
| 에러 `{"error": {"code", "message"}}` | `KkuApiException(code, status)`으로 바꿔서 던짐. 네트워크 실패는 상태 코드 없이 `NETWORK_ERROR` 코드로 구분 |
| 목록 `{"items": [...]}` | `ApiItems<T>`로 한 번에 받음 |
| 필드 `snake_case` | 변환하지 않아요. DTO에 `@SerialName("appointment_id")`처럼 JSON 키를 그대로 적어요 (`KkuNetworkJson`) |

**화면에서 API를 직접 부르지 않아요.** 기능마다 저장소를 하나 만들고, ViewModel이 저장소를 써요.

- 모델은 `data/model/`에 단수 명사의 `@Serializable` 클래스로 두고, 모든 필드에 `@SerialName("snake_case")`를 명시해요. 저장소(`data/repository/<기능>Repository`)는 이 모델을 그대로 돌려줘요.
- 에러 분기는 `KkuApiException.code`(서버가 정한 에러 코드)로 해요. `message`는 개발자용이라 사용자에게 그대로 보여 주지 않아요. 401은 네트워크 계층이 처리하니까 화면에서 따로 처리하지 않아요.
- `data/fake/`의 가짜 저장소와 `data/server/`의 서버 구현이 같은 저장소 인터페이스를 구현해요. `data/di/DataModule`(Hilt)이 `BuildConfig.USE_FAKE_DATA`로 둘 중 하나를 끼워요. 화면 코드는 그대로예요.

### 로그인과 로그아웃

- 로그인·가입·소셜 로그인은 `SessionRepository`(`login`, `signup`, `oauth`)를 써요. 응답의 `access_token`은 `SessionStore.install`이 `EncryptedTokenPersistence`로 암호화해서 저장해요. 소셜 로그인 설정은 [소셜 로그인](social-login.md)을 보세요.
- 로그아웃은 `SessionRepository.logout()` 하나로 끝나요. 순서는 이래요.
  1. `DELETE /devices`(`RemoveDevice`)로 이 기기의 푸시 토큰 해제. 인증이 필요해서 토큰을 지우기 **전**에 불러요. 실패해도 다음 단계로 가요
  2. `POST /auth/logout`
  3. 성공 여부와 상관없이 `SessionStore`가 저장된 토큰을 지우고 `clearAccountData`(`KkuServicesModule`에서 연결)를 불러 사진 캐시(`AuthenticatedImages.clear`)와 계정 데이터를 비워요. 캐시를 안 비우면 같은 기기에서 다음에 로그인한 사람에게 이전 사용자의 사진이 보여요
  4. 세션이 비면 `MainActivity`가 `KkuRoute.Login`으로 이동해요
- 토큰이 만료돼서(401) 로그인 화면으로 가는 경우는 `SessionStore.expire`가 3·4를 대신 해요.

### 푸시 알림

FCM 토큰 등록과 푸시 탭 처리는 `push/KkuPush.kt`의 `KkuPushCoordinator`가 맡아요. 다른 기능에서는 아래 세 군데만 부르면 돼요.

| 언제 | 할 일 | 담당 |
|---|---|---|
| 약속을 만들거나 참여한 직후 | 푸시 권한을 묻고(`KkuNotificationPrompt.kt`) 약속 화면으로 이동 | 최서준 |
| 로그인 성공 직후 | 이미 알림을 허용한 기기면 `KkuPushCoordinator.sync()`가 FCM 토큰을 `POST /devices`로 등록 | 김준엽 |
| 로그아웃 (토큰을 지우기 **전**) | `SessionRepository.logout()`이 `DELETE /devices` | 김준엽 |

- 푸시를 탭하면 서버가 넣은 `data.screen`(`level_input`, `result`, `feedback`)을 `pushDestination`이 `KkuRoute`로 바꿔 이동해요. 친구 요청(`friends`)은 `appointment_id` 없이 와서 `pushTarget`이 09 친구 탭으로 보내요.
- 앱이 켜져 있을 때 온 푸시는 `KkuPushEffects`가 앱 안 안내(스낵바)로 보여 줘요. 친구 요청은 제목 대신 본문을 보여 주고, 09 친구 화면이 보이고 있으면 `KkuPushCoordinator.friendRequests`를 받아 목록을 다시 받아요.
- Firebase 초기화에 실패해도 푸시만 꺼지고 나머지는 그대로 동작해야 해요. 테스트는 Firebase 없이 돌아야 해요.

## 5. 상태 관리

| 상황 | 쓸 것 |
|---|---|
| 화면 안에서만 쓰는 값 (입력 중인 텍스트, 슬라이더 값, 탭 선택) | Composable의 `remember { mutableStateOf(...) }` |
| 서버에서 읽어 오는 데이터, 서버 데이터를 바꾸는 동작 | ViewModel의 `StateFlow<UiState>` |
| 여러 화면이 같이 보는 값 (로그인한 사용자 등) | `data/`의 저장소가 `StateFlow`로 들고 있다가 ViewModel이 받아 써요 |

- 로딩·성공·실패는 `UiState`의 필드로 표현해서 화면이 상태만 보고 그리게 해요.
- 상태는 `collectAsStateWithLifecycle()`로 읽어요.
- ViewModel 테스트에서는 가짜 저장소를 생성자로 넘기고 `kotlinx-coroutines-test`로 코루틴을 돌려요.

## 6. 네이밍

| 대상 | 규칙 | 예 |
|---|---|---|
| 파일 | 안의 대표 클래스 이름, `PascalCase.kt` | `LevelInputScreen.kt` |
| 화면 | `<이름>Screen`(그리기), `<이름>Route`(상태 연결) | `LevelInputScreen`, `LevelInputRoute` |
| ViewModel, UiState | `<이름>ViewModel`, `<이름>UiState` | `LevelInputViewModel` |
| 공통 컴포넌트 | `App<이름>` (Figma 컴포넌트 대응) | `AppPrimaryButton`, `AppCard` |
| 저장소 | `<기능>Repository` | `PhotoRepository` |
| 모델 | 단수 명사 `@Serializable`, 필드는 `camelCase` + `@SerialName` | `LevelPhoto.thumbUrl` ← JSON `thumb_url` |
| 화면 doc 주석 | `/** <화면 번호> <화면 이름> */` | `/** 05 레벨 입력 */` |
| TODO | `TODO(분류): 내용` | `TODO(design)`, `TODO(api)` |

## 7. 커밋·PR

- 브랜치, 커밋 메시지, 리뷰·병합 규칙은 루트 [README의 협업 규칙](../../README.md#협업-규칙)을 따라요. 앱 작업의 영역 이름은 `app`이고, 코드는 `android-app/`에 있어요.
- PR 전에 `./gradlew lint testDebugUnitTest assembleDebug` 통과. 화면이 바뀌면 스크린샷을 PR에 붙여요.
- `core/`, `navigation/` 변경은 손의권 리뷰.
