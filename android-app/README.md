# kkulevel android-app

꾸레벨 (KkuLevel) Android 앱이에요. Kotlin과 Jetpack Compose로 만들어요.

## 준비

- JDK 17 이상. 빌드에는 JDK 17을 쓰는데, 컴퓨터에 17이 없으면 Gradle이 받아 와요.
- Android SDK. Android Studio를 설치하면 같이 깔려요. 처음 빌드할 때 필요한 플랫폼(Android 37)이 없으면 Android Studio의 SDK Manager에서 받아요.
- Gradle은 따로 설치하지 않아요. 폴더 안의 `./gradlew`를 써요.

Android Studio에서는 `android-app/` 폴더를 열면 돼요. 터미널에서 빌드한다면 SDK 위치를 `android-app/local.properties`에 적어요. Android Studio로 한 번 열면 이 줄을 자동으로 만들어 줘요.

```properties
sdk.dir=/Users/<이름>/Library/Android/sdk
```

## 빌드하고 실행하기

`android-app/` 폴더에서 실행해요.

```sh
./gradlew assembleDebug                       # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug                        # 켜 둔 에뮬레이터나 연결한 기기에 설치
```

설치한 뒤 런처에서 "꾸레벨"을 눌러 열어요. Android Studio에서는 `app` 실행 구성을 고르고 Run을 눌러도 돼요.

## 키 넣기

키 3개를 `android-app/local.properties`에 적어요. 이 파일은 커밋되지 않아요(`.gitignore`). 값은 팀 비밀 공유 채널에서 받아요. 키를 어디서 만들었는지는 [`docs/social-login.md`](docs/social-login.md)에 있어요.

```properties
API_BASE_URL=http://10.0.2.2:8080
KAKAO_NATIVE_APP_KEY=<카카오 네이티브 앱 키>
GOOGLE_SERVER_CLIENT_ID=<구글 웹 클라이언트 ID>
```

| 키 | 쓰는 곳 | 없으면 |
|---|---|---|
| `API_BASE_URL` | 서버 주소 (`BuildConfig.API_BASE_URL`) | debug는 `http://10.0.2.2:8080`(에뮬레이터에서 내 PC의 서버). release는 빌드가 멈춰요 |
| `KAKAO_NATIVE_APP_KEY` | 카카오 SDK 초기화, 로그인 뒤 돌아오는 주소 `kakao<키>://oauth` | 빌드는 돼요. 카카오 로그인만 못 써요 (매니페스트에는 `kakaodisabled`) |
| `GOOGLE_SERVER_CLIENT_ID` | 구글 로그인 ID Token을 받을 서버 클라이언트 ID | 빌드는 돼요. 구글 로그인만 못 써요 (빈 문자열) |

`local.properties` 대신 Gradle 속성(`./gradlew assembleDebug -PAPI_BASE_URL=...`)이나 같은 이름의 환경 변수로 넣어도 돼요. 셋 다 있으면 `local.properties`가 먼저예요.

- debug 빌드는 http 주소로도 통신할 수 있어요. release 빌드는 https만 돼요.
- debug 빌드는 사진·피드백 등 #191 저장소에 가짜 데이터를 기본으로 써요. 서버 데이터로 검증하려면 `./gradlew installDebug -PUSE_FAKE_DATA=false`를 실행하거나 `local.properties`에 `USE_FAKE_DATA=false`를 넣어요. 가짜 저장소도 서버와 같은 `code`와 상태 코드의 `KkuApiException`을 던져서 화면은 두 저장소를 같은 방식으로 받아요. 로그인과 가입은 두 모드 모두 설정한 서버에 접속해요.
- debug도 패키지 이름이 `com.kkulevel.kkulevel`이에요. Firebase, 구글 OAuth, 카카오에 이 이름으로 등록돼 있어서 바꾸지 않아요.

### 내 PC의 debug 서명 등록하기

debug 키는 PC마다 달라서 소셜 로그인을 쓰려면 내 PC의 SHA-1(구글)과 키 해시(카카오)가 콘솔에 등록돼 있어야 해요. 아래 명령이 `~/.android/debug.keystore`에서 두 값을 뽑아 보여 줘요. 키스토어가 없으면 `./gradlew assembleDebug`를 한 번 돌린 뒤 다시 실행해요.

```sh
./gradlew :app:socialSigningInfo
```

나온 값은 Issue나 PR에 올리지 말고 팀 비공개 채널로 키 관리자에게 보내요. 등록하는 곳은 [`docs/social-login.md`](docs/social-login.md)의 "콘솔 설정"에 있어요.

### release 빌드

운영 서버 주소는 레포에 적지 않아요. release를 빌드하려면 `local.properties`에 `API_BASE_URL=<운영 서버 주소>`를 꼭 넣어요. 없으면 아래 오류로 멈춰요. debug 빌드, `lint`, `testDebugUnitTest`에는 영향이 없어요. `./gradlew build`는 release도 같이 빌드해서 멈춰요.

```text
release 빌드에는 API_BASE_URL이 필요해요. android-app/local.properties에 API_BASE_URL=<운영 서버 주소>를 넣어 주세요
```

```sh
./gradlew assembleRelease
```

release도 지금은 debug 키로 서명해요. 배포용 서명 키는 나중에 따로 정해요.

## 에뮬레이터에서 확인하기

Medium_Phone(Android 17, API 37) 에뮬레이터로 확인했어요.

- 계측 테스트: 켜 둔 에뮬레이터에서 `./gradlew connectedDebugAndroidTest`를 실행해요. Espresso는 3.7.0 이상이어야 해요. 3.5.0은 API 37 에뮬레이터에서 `InputManager.getInstance`를 찾지 못해 모든 테스트가 `NoSuchMethodException`으로 실패해요. `build.gradle.kts`에 3.7.0을 직접 넣어 뒀어요.
- 로컬 서버: Android 17부터 앱이 `10.0.2.2` 같은 로컬 네트워크 주소에 접속하려면 `ACCESS_LOCAL_NETWORK` 권한이 있어야 해요. 없으면 연결이 SYN-SENT에서 멈춰요(`adb shell`은 앱이 아니라서 붙어요). debug 매니페스트에 선언해 뒀으니 설치한 뒤 한 번 허용해요.

```sh
adb shell pm grant com.kkulevel.kkulevel android.permission.ACCESS_LOCAL_NETWORK
```

앱을 지우고 다시 설치하면 다시 허용해야 해요.

권한 없이도 `adb reverse tcp:8080 tcp:8080`을 한 뒤 `-PAPI_BASE_URL=http://localhost:8080`으로 빌드하면 로컬 서버에 붙어요.

## PR 올리기 전에

```sh
./gradlew lint testDebugUnitTest assembleDebug
```

`:app:kspDebugKotlin`이 `Number of loaded files in snapshots differs`로 실패하면 `./gradlew clean`을 한 뒤 다시 돌려요.

## 의존성 바꾸기 (lockfile)

라이브러리 버전은 `gradle/libs.versions.toml`에서 관리해요. 앱에 들어가는 의존성(compile·runtime classpath) 버전을 `app/gradle.lockfile`에 고정해 두고, CI의 osv-scanner가 이 파일로 취약점을 찾아요. lint 도구나 KSP 처리기처럼 앱에 들어가지 않는 빌드 도구는 고정하지 않아요. 버전을 바꾸거나 라이브러리를 더하면 lockfile을 다시 만들어서 같이 커밋해요. Dependabot PR에 lockfile이 같이 바뀌지 않았으면 그 브랜치에서 아래 명령을 돌려 커밋해요.

```sh
./gradlew :app:dependencies --write-locks
```

## 폴더 구조

코드는 `app/src/main/java/com/kkulevel/kkulevel/` 아래에 있어요.

| 폴더 | 내용 |
|---|---|
| `KkuLevelApplication.kt`, `MainActivity.kt` | 앱 시작점 (Hilt) |
| `core/network/`, `core/session/` | Retrofit·OkHttp 설정, 로그인 세션 |
| `core/designsystem/` | 테마, 디자인 토큰, 공통 컴포넌트 |
| `navigation/` | 화면 경로, 탭바, NavHost |
| `data/` | 저장소, 서버 구현과 가짜 데이터 |
| `push/` | FCM 푸시 받기와 알림을 누르면 화면 이동 |
| `feature/<화면>/` | 화면 하나. 그 화면의 Issue가 맡아요 |

새 화면은 `feature/sample/`을 복사해서 시작해요. 규칙은 [`docs/conventions.md`](docs/conventions.md)에 있어요.

- `SampleUiState.kt`: 화면이 그릴 값
- `SampleViewModel.kt`: `@HiltViewModel`. 상태를 `StateFlow<SampleUiState>`로 내보내요
- `SampleScreen.kt`: `SampleRoute`가 `hiltViewModel()`로 ViewModel을 받아 `collectAsStateWithLifecycle()`로 상태를 읽고, 상태만 받아 그리는 `SampleScreen`에 넘겨요. `SampleScreen`은 `@Preview`로 바로 볼 수 있어요
- 테스트: `app/src/test/java/com/kkulevel/kkulevel/feature/sample/SampleViewModelTest.kt`
