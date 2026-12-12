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
| 푸시 알림 탭 → 화면 이동 | 백스택을 비우고 이동 (`data.screen` → 화면 경로) |

## 3. 공통 컴포넌트와 테마

> 테마·토큰은 #188, 공통 컴포넌트는 #192·#194에서 만들어요. 아래는 그때 지킬 규칙이에요.

색·글자·간격은 **직접 숫자를 쓰지 말고** `core/designsystem/`의 토큰을 써요. Figma 값을 그대로 옮겨 둔 거라서 디자인이 바뀌면 토큰만 고치면 돼요. 공통 컴포넌트(입력칸, 주·보조 버튼, 레벨 슬라이더, 탭바, 카드·뱃지, 서버 사진 이미지)도 같은 폴더에 둬요. 새로 만들기 전에 있는지 먼저 찾아봐요.

Figma에 없어서 임시로 정한 값(에러 색, 비활성 버튼, 탭 활성 색, 폰트 파일 등)은 `TODO(design)` 주석으로 표시해요. 디자인이 정해지면 그 값만 바꿔요.

## 4. API 호출

> 네트워크·세션(토큰 저장, 401, 에러 타입, 목록 래퍼)은 #190, 저장소와 가짜 데이터는 #191, 푸시는 #197, 로그인 화면은 #204·#205에서 구현해요. 아래는 구현이 따를 규칙이에요. 구현이 들어오면 실제 이름으로 고쳐요.

모든 HTTP 요청은 `core/network/`의 Retrofit·OkHttp 한 벌을 거쳐요. 공통 규칙(PLAN §5)은 여기서 처리해서 화면에서 신경 쓸 게 없어요.

| 규칙 | 네트워크 계층이 해 주는 것 |
|---|---|
| base URL | `BuildConfig.API_BASE_URL`을 앞에 붙임 |
| 인증 | 저장된 토큰을 `Authorization: Bearer <token>`으로 자동 첨부. 이메일 로그인(`/auth/login`)·회원가입(`/auth/signup`)과 소셜 로그인(`/auth/oauth/**`)에는 붙이지 않음. `/auth/logout` 등 나머지 auth 요청에는 붙임 |
| 401 | 토큰을 붙인 요청이 401이면 토큰을 지우고 로그인 화면으로 이동. 이메일·소셜 로그인 및 회원가입 실패(공개 인증 경로의 401)는 기기에 예전 토큰이 남아 있어도 그대로 에러로 줌 |
| 에러 `{"error": {"code", "message"}}` | 앱의 에러 타입으로 바꿔서 던짐. 네트워크 실패는 상태 코드 없이 `NETWORK_ERROR` 코드로 구분 |
| 목록 `{"items": [...]}` | 목록 응답 래퍼로 한 번에 받음 |
| 필드 `snake_case` | 변환하지 않아요. DTO에 `@SerialName("appointment_id")`처럼 JSON 키를 그대로 적어요 |

**화면에서 API를 직접 부르지 않아요.** 기능마다 저장소를 하나 만들고, ViewModel이 저장소를 써요.

- 모델은 `data/model/`에 단수 명사의 `@Serializable` 클래스로 두고, 모든 필드에 `@SerialName("snake_case")`를 명시해요. 저장소(`data/repository/<기능>Repository`)는 이 모델을 그대로 돌려줘요.
- 에러 분기는 서버가 정한 에러 코드(`code`)로 해요. `message`는 개발자용이라 사용자에게 그대로 보여 주지 않아요. 401은 네트워크 계층이 처리하니까 화면에서 따로 처리하지 않아요.
- 서버 구현이 없는 동안은 `data/fake/`의 가짜 저장소를 써요. `data/di/DataModule`(Hilt)이 `BuildConfig.USE_FAKE_DATA`로 가짜와 서버 구현을 골라서 끼워요. 화면 코드는 그대로예요.

### 로그인과 로그아웃

- 로그인 응답의 `access_token`을 기기에 암호화해서 저장해요. 소셜 로그인 설정은 [소셜 로그인](social-login.md)을 보세요.
- 로그아웃 순서:
  1. `DELETE /devices` (본문 `{token}`)로 이 기기의 푸시 토큰 해제. 인증이 필요해서 토큰을 지우기 **전**에 불러요
  2. 저장된 세션 토큰 삭제
  3. 사진 캐시 비우기. 캐시 키에 토큰이 들어가지 않으면 같은 기기에서 다음에 로그인한 사람에게 이전 사용자의 사진이 보여요
  4. 로그인 화면으로 이동 (백스택 비우기)
- 토큰이 만료돼서(401) 로그인 화면으로 가는 경우는 네트워크 계층이 2·3을 대신 해요.

### 푸시 알림

FCM 토큰 등록과 푸시 탭 처리는 한 곳에서 맡아요. 다른 기능에서는 아래 세 군데만 부르면 돼요.

| 언제 | 할 일 | 담당 |
|---|---|---|
| 약속을 만들거나 참여한 직후 | 푸시 권한을 묻고 약속 화면으로 이동 | 최서준 |
| 로그인 성공 직후 | 이미 알림을 허용한 기기면 FCM 토큰을 `POST /devices`로 등록 | 김준엽 |
| 로그아웃 (토큰을 지우기 **전**) | `DELETE /devices` | 김준엽 |

- 푸시를 탭하면 서버가 넣은 `data.screen`(`level_input`, `result`, `feedback`)에 맞는 화면으로 이동해요.
- 앱이 켜져 있을 때 온 푸시는 앱 안 안내(스낵바)로 보여 줘요.
- Firebase 초기화에 실패해도 푸시만 꺼지고 나머지는 그대로 동작해야 해요. 테스트는 Firebase 없이 돌아야 해요.

## 5. 상태 관리

> 저장소가 들고 있는 공유 상태는 #191, 화면 연결은 각 화면 Issue에서 구현해요.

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
