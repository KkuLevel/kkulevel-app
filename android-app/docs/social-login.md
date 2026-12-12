# 소셜 로그인 (카카오·구글) 설정

앱이 제공자 SDK로 **ID Token**을 받아 서버 `POST /auth/oauth/{provider}`에 `{id_token, nonce}`로 보내요. 서버가 서명·`iss`·`aud`·`exp`·`nonce`를 검증하고 세션 토큰을 줘요 ([`docs/auth-contract.md`](../../docs/auth-contract.md)).

- 카카오는 Kakao SDK(`com.kakao.sdk:v2-user`)를 `feature/auth/social/KakaoSignInClient.kt`에서, 구글은 Credential Manager와 `googleid`를 `GoogleSignInClient.kt`에서 써서 ID Token을 받아요.
- 두 클라이언트가 `newNonce()`(`SecureRandom`)로 만든 nonce를 SDK와 서버(`SocialLogin`)에 같이 넘겨요. 카카오 SDK는 `KkuLevelApplication.onCreate`가 `initKakao`로 `BuildConfig.KAKAO_NATIVE_APP_KEY`를 넣어 한 번 초기화해요.
- 앱에 들어가는 키는 **공개 값**뿐이에요 (카카오 네이티브 앱 키, 구글 웹 클라이언트 ID). client secret, REST API 키는 넣지 않아요.
- 키가 없는 빌드(`isConfiguredKey`가 false)에서는 카카오 SDK를 초기화하지 않고, 그 버튼을 누르면 "○○ 로그인은 준비 중이에요" 안내가 나와요(`SocialSignInUnavailable`). 이메일 로그인은 그대로 돼요.

## 키 넣기

값은 `android-app/local.properties`, Gradle 속성(`-P`), 환경 변수 중 하나로 넣어요. 자세한 방법은 [`android-app/README.md`](../README.md)의 "키 넣기"에 있어요.

| 키 | 어디에 쓰나 | 서버 env와 맞출 것 |
|---|---|---|
| `KAKAO_NATIVE_APP_KEY` | 카카오 SDK 초기화(`BuildConfig.KAKAO_NATIVE_APP_KEY`), 로그인 뒤 돌아오는 주소 `kakao<키>://oauth` (매니페스트의 `kakaoNativeAppKey` 자리값) | `KAKAO_CLIENT_IDS`에 **네이티브 앱 키** (카카오 ID Token의 `aud`) |
| `GOOGLE_SERVER_CLIENT_ID` | 구글 로그인에서 ID Token을 받을 서버 클라이언트 ID (`BuildConfig.GOOGLE_SERVER_CLIENT_ID`) | `GOOGLE_CLIENT_IDS`에 같은 **웹 클라이언트 ID** |

## 콘솔 설정 (키 발급하는 사람)

**카카오 developers**
1. 앱 만들기 → 앱 키의 **네이티브 앱 키**
2. 카카오 로그인 활성화, **OpenID Connect 활성화** (안 켜면 ID Token이 안 와요)
3. 플랫폼: Android 패키지 `com.kkulevel.kkulevel` + 팀원마다 debug 키 해시 (`./gradlew :app:socialSigningInfo`의 "카카오 키 해시")
4. 동의 항목: 닉네임 등 필요한 것만 (서버는 ID Token의 `sub`만 써요)

**Google Cloud 콘솔** (Firebase 프로젝트와 같은 프로젝트)
1. OAuth 동의 화면
2. OAuth 클라이언트 ID 두 개
   - **웹 애플리케이션**: 이 값이 `GOOGLE_SERVER_CLIENT_ID`이자 서버 `GOOGLE_CLIENT_IDS`
   - **Android**: 패키지 `com.kkulevel.kkulevel` + 팀원마다 debug 서명 SHA-1 (`./gradlew :app:socialSigningInfo`의 "SHA-1"). 앱 코드에는 안 넣어요

팀원은 `android-app/`에서 `./gradlew :app:socialSigningInfo`를 실행해 나온 SHA-1과 키 해시를 팀 비공개 채널로 보내요. Issue나 PR에는 올리지 않아요. release도 지금은 debug 키로 서명하니까 SHA-1과 키 해시는 debug 키 것을 등록해요. 배포용 서명 키를 정하면 그 값도 추가해요.

## 확인할 것

**실기기 로그인은 키를 받은 뒤에 확인해야 해요** (카카오톡 앱 로그인, 카카오계정 웹 로그인, 구글 계정 선택 → 서버 200).
