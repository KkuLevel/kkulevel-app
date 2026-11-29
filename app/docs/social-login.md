# 소셜 로그인 (카카오·구글) 설정

앱이 제공자 SDK로 **ID Token**을 받아 서버 `POST /auth/oauth/{provider}`에 `{id_token, nonce}`로 보내요. 서버가 서명·`iss`·`aud`·`exp`·`nonce`를 검증하고 세션 토큰을 줘요 (`docs/auth-contract.md`).

- 코드: `lib/features/auth/data/sdk_social_sign_in.dart` (SDK 호출), `social_sign_in.dart` (`SocialKeys`, provider)
- 앱에 들어가는 키는 **공개 값**뿐이에요 (카카오 네이티브 앱 키, 구글 client ID). client secret, REST API 키는 넣지 않아요.
- 키가 없는 빌드에서는 그 버튼을 누르면 "○○ 로그인은 준비 중이에요" 안내가 나와요. 이메일 로그인은 그대로 돼요.
- `--dart-define=FAKE_AUTH=true`면 SDK와 서버 없이 가짜 로그인이에요.

## 실행

```bash
flutter run \
  --dart-define=API_BASE_URL=https://<서버> \
  --dart-define=KAKAO_NATIVE_APP_KEY=<카카오 네이티브 앱 키> \
  --dart-define=GOOGLE_SERVER_CLIENT_ID=<구글 웹 클라이언트 ID> \
  --dart-define=GOOGLE_IOS_CLIENT_ID=<구글 iOS 클라이언트 ID>   # iOS만
```

| dart-define | 어디에 쓰나 | 서버 env와 맞출 것 |
|---|---|---|
| `KAKAO_NATIVE_APP_KEY` | `KakaoSdk.init`, Android 리다이렉트 scheme `kakao<키>` | `KAKAO_CLIENT_IDS`에 **네이티브 앱 키** (카카오 ID Token의 `aud`) |
| `GOOGLE_SERVER_CLIENT_ID` | `GoogleSignIn.initialize(serverClientId:)` | `GOOGLE_CLIENT_IDS`에 같은 **웹 클라이언트 ID** |
| `GOOGLE_IOS_CLIENT_ID` | iOS `GoogleSignIn.initialize(clientId:)` | 없음 |

Android 매니페스트의 카카오 scheme은 `android/app/build.gradle.kts`가 dart-define에서 읽어 넣어요. iOS는 Info.plist가 dart-define을 못 읽어서 `ios/Flutter/SocialKeys.xcconfig`를 따로 만들어요 (`SocialKeys.xcconfig.example` 복사, gitignore).

## 콘솔 설정 (키 발급하는 사람)

**카카오 developers**
1. 앱 만들기 → 앱 키의 **네이티브 앱 키**
2. 카카오 로그인 활성화, **OpenID Connect 활성화** (안 켜면 ID Token이 안 와요)
3. 플랫폼: Android 패키지 `com.kkulevel.kkulevel` + 키 해시, iOS 번들 ID
4. 동의 항목: 닉네임 등 필요한 것만 (서버는 ID Token의 `sub`만 써요)

**Google Cloud 콘솔** (Firebase 프로젝트와 같은 프로젝트)
1. OAuth 동의 화면
2. OAuth 클라이언트 ID 세 개
   - **웹 애플리케이션**: 이 값이 `GOOGLE_SERVER_CLIENT_ID`이자 서버 `GOOGLE_CLIENT_IDS`
   - **Android**: 패키지 `com.kkulevel.kkulevel` + 서명 인증서 SHA-1 (`cd android && ./gradlew signingReport`). 앱 코드에는 안 넣어요
   - **iOS**: 번들 ID. 이 값이 `GOOGLE_IOS_CLIENT_ID`, 거꾸로 쓴 값이 `GOOGLE_REVERSED_CLIENT_ID`

## 확인한 것과 못 한 것

- 단위 테스트: nonce 전달, 키 없음 → 준비 중, ID Token 없음 → 실패, 취소 → 조용히 닫힘
- Android debug 빌드에서 매니페스트에 `kakao<키>://oauth`가 들어가는 것
- **실기기 로그인은 키를 받은 뒤에 확인해야 해요** (카카오톡 앱 로그인, 카카오계정 웹 로그인, 구글 계정 선택 → 서버 200)
