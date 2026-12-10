# 담당 화면과 공통 코드 연결

이 소스는 [팀 이관 계획](../plan/kotlin-migration.md)의 `android-app/app` 소스 경로에 들어간다. 초기 Kotlin 구현과 서버 검증 기록은 로컬 커밋 `da1ba87`에 있다.

## 앱 뼈대와 연결

- #184의 Gradle 설정과 Hilt Application 위에 공통 코드를 얹었다. Activity가 KkuTheme과 KkuNavigation을 실행한다. 로그인·온보딩·홈 피드백·마이·사진 경로는 실제 화면을 연다. 약속 생성·참여·결과 등의 경로는 담당 화면 PR을 연결할 때 KkuRoutePlaceholder를 교체한다.
- Activity가 최초 인텐트와 onNewIntent를 KkuPushCoordinator에 주고, NavHost 바깥의 효과에서 알림 탭과 포그라운드 메시지를 처리한다. FCM 서비스·기본 채널과 사진 촬영용 FileProvider는 [매니페스트](app/src/main/AndroidManifest.xml)에 등록되어 있다.
- SessionRepository가 서버 세션을 저장하면 signedInDestination 기준으로 닉네임·온보딩·홈으로 연결한다. Activity는 로그아웃·보호 API 401로 활성 세션이 사라지면 로그인으로 이동하고 저장된 탭 기록을 지운다.

## #230 로그인·온보딩과 공통 세션

| #230 임시 계약 | 공통 코드 쪽 연결 |
|---|---|
| AuthSession과 AuthUser | SessionRepository의 이메일·소셜 로그인과 가입, SessionStore.state의 SessionUser를 사용한다. 저장된 SessionUser의 닉네임과 온보딩 완료 여부에 따라 다음 화면을 연다. |
| PendingInviteCode | SessionStore.pendingInvite를 읽고 keepInvite(null)로 소비한다. 계정이 바뀌거나 세션이 끝나면 저장소가 코드를 지운다. |
| ApiFailure | KkuApiException.code를 사용한다. 연결 실패는 NETWORK_ERROR, 시간 초과는 TIMEOUT이다. |
| 소셜 nonce | SocialLogin.nonce는 nullable이다. 클라이언트가 nonce를 제공하지 않으면 JSON에서 그 키를 생략한다. |
| PATCH /users/me 및 온보딩 저장소 | #191에서 제공한다. PATCH 성공 후 세션의 닉네임을 갱신하고, 세션 정리 단계에 온보딩·사진·피드백 데이터 정리를 연결했다. |

## 기능 연결

| 경로 | 연결 |
|---|---|
| 04·04-B → 04-C | 약속 생성·참여 성공 뒤 `KkuNotificationPrompt.shouldAsk()` 결과와 생성·참여 구분을 `afterAppointmentEntry`에 넘긴다. 권한 시트가 닫히면 `finishNotificationPrompt`로 10을 연다. |
| 07-B | #191 피드백 조회 결과를 `KkuFeedbackUiState`로 전달한다. 제출 성공·중복 시 대기 목록을 갱신한다. (사용 불가)는 화면 상태, `SCALE_NOT_FOUND`는 `needsScale`로 전달한다. 제출 성공과 건너뛰기는 진입 화면으로 돌아간다. |
| 08-A | #191 사진 목록을 `KkuLevelPhoto` UI 모델로 매핑하고 세션의 프로필을 전달한다. 로그아웃은 세션 저장소를 거친다. |
| 08-B·08-C·08-D | 사진 조회·삭제·레벨 변경은 #191 저장소를 호출한다. 카메라·앨범에서 선택한 URI와 원래 슬롯을 `PhotoRegister`에 전달한다. 파일을 `encodeKkuPhoto`로 JPEG로 만든 뒤 저장소에 넘기고, 성공하면 바뀐 사진 목록을 갱신하고 `finishPhotoRegistration`을 호출한다. |
| 06 → 08-C → 08-D | `PhotoSource`와 `PhotoRegister`에 `returnToResult = true`를 넘긴다. 결과 화면은 `savedPhotoLevel`을 수신해 해당 레벨을 갱신한 뒤 `consumeSavedPhotoLevel`로 비운다. |

실제 Flutter 동작 비교와 Firebase 콘솔 메시지 검증은 뼈대·저장소·화면 연결 후 #222에서 진행한다.

## #191 저장소 PR 연결

- [#233](https://github.com/KkuLevel/kkulevel-app/pull/233)의 `@Contextual OffsetDateTime` 모델은 `KkuNetworkJson`으로 읽는다. 직렬화·역직렬화에서 원래 UTC 오프셋을 보존한다.
- [#234](https://github.com/KkuLevel/kkulevel-app/pull/234)의 `DataModule`은 `KkuServicesModule`이 제공하는 Retrofit을 주입받는다. 두 브랜치를 연결할 때 임시 Retrofit 모듈과 임시 목록 DTO를 `KkuNetworkJson`·`ApiItems`로 치환한다.
- Bearer 인터셉터는 HTTP 오류 응답을 그대로 반환한다. `kkuApiCall`의 오류 변환은 저장소의 전송 오류 재시도 바깥에서 사용한다.

서버 데이터로 확인하려면 `android-app/`에서 `./gradlew installDebug -PUSE_FAKE_DATA=false`를 실행한다. 기본 에뮬레이터 서버 주소는 `http://10.0.2.2:8080`이다.

Pixel 7 Pro 에뮬레이터와 로컬 Spring Boot·PostgreSQL에서 이메일 로그인·로그아웃, 기준 착장 15개 재평가, 앨범 사진 등록·교체·레벨 이동·삭제, 피드백 제출을 확인했다. 사진 이동·삭제, 재평가, 피드백 응답은 DB에서도 확인했다.
