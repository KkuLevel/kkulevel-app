# 담당 화면과 공통 코드 연결

이 소스는 [팀 이관 계획](../plan/kotlin-migration.md)의 `android-app/app` 소스 경로에 들어간다. 초기 Kotlin 구현과 서버 검증 기록은 로컬 커밋 `da1ba87`에 있다.

## 앱 뼈대와 연결

- 프로젝트 뼈대(#184)에서 Hilt와 Kotlin serialization 플러그인을 켜고 `BuildConfig.API_BASE_URL`을 만든다. 공통 코드가 사용하는 라이브러리는 Navigation Compose, Retrofit의 kotlinx.serialization 변환기와 OkHttp, DataStore Preferences, Tink Android, Coil 3 Compose·OkHttp, Compose Preview와 Firebase Messaging이다.
- Hilt `Application`과 `Activity`를 설정한다. `KkuTheme` 안에 `KkuNavigation`을 호출하고, 화면 람다에서 경로별 화면에 `PaddingValues`를 넘긴다. `SessionRepository.login/signup/oauth`가 반환한 결과에 따라 닉네임·온보딩·홈으로 이동한다. 로그아웃 및 보호 API 401 이후에는 `KkuNavigator.returnToLogin()`에서 기존 탐색 기록을 정리한다.
- `Activity.onCreate`와 `onNewIntent`의 알림 인텐트를 Hilt의 `KkuPushCoordinator.handleTap`에 전달하고, `KkuNavigation(rootEffects = { ... })`에서 `KkuPushEffects`를 한 번만 호출한다. `readyForAppointments`는 인증·온보딩 경로가 끝나고 홈이 열린 뒤 켠다.
- 아래 항목을 앱 매니페스트의 `application`에 연결한다. 앱 뼈대에 같은 선언이 있다면 그 선언을 갱신한다.

```xml
<service android:name=".push.KkuFirebaseMessagingService" android:exported="false">
    <intent-filter>
        <action android:name="com.google.firebase.MESSAGING_EVENT" />
    </intent-filter>
</service>
<meta-data android:name="com.google.firebase.messaging.default_notification_channel_id"
    android:value="appointments" />
<provider android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.files"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/kkulevel_photo_paths" />
</provider>
```

## 기능 연결

| 경로 | 연결 |
|---|---|
| 04·04-B → 04-C | 약속 생성·참여 성공 뒤 `KkuNotificationPrompt.shouldAsk()` 결과와 생성·참여 구분을 `afterAppointmentEntry`에 넘긴다. 권한 시트가 닫히면 `finishNotificationPrompt`로 10을 연다. |
| 07-B | #191 피드백 조회 결과를 `KkuFeedbackUiState`로 전달한다. 제출 성공·중복 시 대기 목록을 갱신한다. (사용 불가)는 화면 상태, `SCALE_NOT_FOUND`는 `needsScale`로 전달한다. 제출 성공과 건너뛰기는 진입 화면으로 돌아간다. |
| 08-A | #191 사진 목록을 `KkuLevelPhoto` UI 모델로 매핑하고 세션의 프로필을 전달한다. 로그아웃은 세션 저장소를 거친다. |
| 08-B·08-C·08-D | 사진 조회·삭제·레벨 변경은 #191 저장소를 호출한다. 카메라·앨범에서 선택한 URI와 원래 슬롯을 `PhotoRegister`에 전달한다. 파일을 `encodeKkuPhoto`로 JPEG로 만든 뒤 저장소에 넘기고, 성공하면 바뀐 사진 목록을 갱신하고 `finishPhotoRegistration`을 호출한다. |
| 06 → 08-C → 08-D | `PhotoSource`와 `PhotoRegister`에 `returnToResult = true`를 넘긴다. 결과 화면은 `savedPhotoLevel`을 수신해 해당 레벨을 갱신한 뒤 `consumeSavedPhotoLevel`로 비운다. |

실제 Flutter 동작 비교와 Firebase 콘솔 메시지 검증은 뼈대·저장소·화면 연결 후 #222에서 진행한다.
