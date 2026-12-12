# 담당 화면과 공통 코드 연결

이 소스는 [팀 이관 계획](../plan/kotlin-migration.md)의 `android-app/app` 소스 경로에 들어간다. 초기 Kotlin 구현과 서버 검증 기록은 로컬 커밋 `da1ba87`에 있다.

## #222 최종 Flutter 비교 (2026-12-12)

Android 14 에뮬레이터에서 Kotlin `821aa98`과 Flutter 비교 기준 `282b39c`를 같은 로컬 서버에 연결했다. 자세한 결과는 [#222 검증 댓글](https://github.com/KkuLevel/kkulevel-app/issues/222#issuecomment-7651500313)에 남겼다.

| 검증 | 비교 결과 |
|---|---|
| 04-C 알림 권한 | 두 앱 모두 약속 생성 뒤 안내를 표시했다. ‘알림 켜기’에서 OS 권한을 허용한 뒤 약속 상세로 이동했다. Kotlin의 바텀시트와 Flutter의 별도 화면은 #183에 기록된 차이다. |
| 07-A 푸시 | 전경·백그라운드·프로세스 종료 상태에서 알림의 세 목적지(05 레벨 입력, 06 결과, 07-B 피드백)를 확인했다. 종료 상태에서도 두 앱 모두 저장된 세션으로 해당 약속 화면을 열었다. |
| 07-B 피드백 | 건너뛰면 대기 목록에 남았다. ‘비슷했어’를 제출하면 두 앱 모두 대기 목록에서 빠지고 서버에 `similar`가 저장됐다. |
| 08-A~08-D 사진 | 두 앱에서 앨범 사진을 교체한 뒤 사진 ID와 슬롯을 유지한 채 이미지가 바뀌었다. 레벨 이동·삭제가 서버 목록에 반영됐고 다른 계정에는 사진이 보이지 않았다. 카메라 등록 비교는 아래 12/10 기록에 있다. |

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
| 04·04-B → 04-C | 약속 생성·참여 성공 뒤 `afterAppointmentEntry`를 호출하면 `KkuNotificationPrompt.shouldAsk()`가 권한 시트 표시 여부를 판단한다. 시트를 띄울 때는 10 위에 표시하고, 닫히면 상세 화면에 남는다. |
| 07-B | #191 피드백 조회 결과를 `KkuFeedbackUiState`로 전달한다. 제출 성공·중복 시 대기 목록을 갱신한다. (사용 불가)는 화면 상태, `SCALE_NOT_FOUND`는 `needsScale`로 전달한다. 제출 성공과 건너뛰기는 진입 화면으로 돌아간다. |
| 08-A | #191 사진 목록을 `KkuLevelPhoto` UI 모델로 매핑하고 세션의 프로필을 전달한다. 로그아웃은 세션 저장소를 거친다. |
| 08-B·08-C·08-D | 사진 조회·삭제·레벨 변경은 #191 저장소를 호출한다. 새 사진은 카메라·앨범에서 선택한 URI와 슬롯을 `PhotoRegister`에 전달해 저장한다. 기존 사진 교체는 선택 직후 JPEG로 변환해 저장하고 사진 관리로 돌아간다. |
| 06 → 08-C → 08-D | `PhotoSource`와 `PhotoRegister`에 `returnToResult = true`를 넘긴다. 결과 화면은 `savedPhotoLevel`을 수신해 해당 레벨을 갱신한 뒤 `consumeSavedPhotoLevel`로 비운다. |

## #191 저장소 PR 연결

- [#233](https://github.com/KkuLevel/kkulevel-app/pull/233)의 `@Contextual OffsetDateTime` 모델은 `KkuNetworkJson`으로 읽는다. 직렬화·역직렬화에서 원래 UTC 오프셋을 보존한다.
- [#234](https://github.com/KkuLevel/kkulevel-app/pull/234)의 `DataModule`은 `KkuServicesModule`이 제공하는 Retrofit을 주입받는다. 두 브랜치를 연결할 때 임시 Retrofit 모듈과 임시 목록 DTO를 `KkuNetworkJson`·`ApiItems`로 치환한다.
- Bearer 인터셉터는 HTTP 오류 응답을 그대로 반환한다. `kkuApiCall`의 오류 변환은 저장소의 전송 오류 재시도 바깥에서 사용한다.

서버 데이터로 확인하려면 `android-app/`에서 `./gradlew installDebug -PUSE_FAKE_DATA=false`를 실행한다. 기본 에뮬레이터 서버 주소는 `http://10.0.2.2:8080`이다.

Pixel 7 Pro 에뮬레이터와 로컬 Spring Boot·PostgreSQL에서 이메일 로그인·로그아웃, 기준 착장 15개 재평가, 앨범 사진 등록·교체·레벨 이동·삭제, 피드백 제출을 확인했다. 사진 이동·삭제, 재평가, 피드백 응답은 DB에서도 확인했다.

## #222 검증 기록 (2026-12-10)

Kotlin `8c8ae0c`와 같은 커밋의 Flutter 디버그 APK를 Pixel 7 Pro(Android 14) 에뮬레이터에서 돌렸다. 둘 다 같은 로컬 Spring Boot·PostgreSQL에 연결하고, 같은 조건의 테스트 계정 두 개와 피드백 대상 약속을 각각 만들었다.

| 흐름 | 결과 |
|---|---|
| 08-A~08-D 사진 | 두 앱 모두 카메라 촬영·등록, 교체, 레벨 이동, 삭제를 확인했다. 원래 사용자의 사진이 DB에 남아 있을 때 두 번째 계정에서 해당 슬롯이 비어 있었다. |
| 사진 교체 시 화면 | Flutter는 촬영을 확인하면 즉시 저장하고 사진 관리로 돌아갔다. Kotlin은 사진 등록 화면에서 저장을 한 번 더 누르면 마이페이지로 돌아갔다. |
| 07-B 피드백 | 두 앱 모두 건너뛰면 대기 항목이 남고 DB에 응답이 없었다. ‘비슷했어’를 제출하면 DB에 `similar`가 저장됐다. |
| 04-C 권한 요청 | Flutter에서 약속 생성 뒤 ‘알림 켜기’를 눌러 Android 권한을 허용했고 토큰이 서버에 등록됐다. Kotlin 통합 브랜치에서는 약속 생성·참여 뒤 권한 시트로 진입하는 경로가 연결되기 전이라, 푸시 시험용 권한을 ADB로 허용했다. |
| 알림 인텐트 | 로그인한 Kotlin 앱에 `level_input`, `result`, `feedback` 인텐트를 각각 전달했다. 피드백은 실제 화면을 열고, 레벨 입력과 결과는 해당 경로의 임시 화면을 열었다. |
| Flutter 실제 푸시 | 전경 스낵바의 ‘보기’와 백그라운드 시스템 알림 탭에서 `level_input`, `result`, `feedback`이 각각 실제 화면을 열었다. |
| Kotlin 실제 푸시 | Firebase HTTP v1의 단일 등록 토큰 메시지로 시험했다. 전경 스낵바의 ‘보기’와 백그라운드 시스템 알림 탭에서 세 타입 모두 목적 경로를 열었다. 프로세스를 종료한 뒤에는 세 타입 모두 로그인 화면을 먼저 열었다. `level_input`은 재로그인 뒤 목적 경로로 이동했다. |
| 프로세스 종료 후 Flutter 실제 푸시 | 프로세스 종료를 확인한 뒤 세 알림을 각각 발송했다. Flutter는 다시 로그인하지 않고 레벨 입력·결과·피드백 화면을 바로 열었다. |

사진 교체 화면과 종료 상태 푸시 동작이 달랐다. #222 댓글과 별도 버그 Issue는 게시하지 않았다.

2026-12-11 수동 재검증에서 Kotlin의 백그라운드 피드백 알림은 바로 피드백 화면을 열었다. 동일 계정의 앱 프로세스를 종료한 뒤 실제 Firebase 알림을 누르면 로그인 화면이 먼저 열렸으며, 같은 계정으로 다시 로그인하자 보류 중이던 알림의 피드백 화면으로 이동했다. 해당 약속에 이미 제출된 응답이 있어 화면에는 피드백을 남길 수 없다는 안내가 표시됐다.

### 종료 상태 푸시 수정 후 재검증 (2026-12-11)

앱 시작 시 저장된 암호화 토큰을 읽고 `GET /users/me`에서 유효한 세션을 확인한 뒤 홈·닉네임·온보딩 중 해당 화면을 연다. 401이면 저장 토큰을 지우고 로그인 화면을 연다. 일시적인 서버 오류는 토큰을 보존하고 다시 확인할 수 있다.

로컬 서버와 Pixel 7 Pro에서 프로세스가 종료된 것을 확인한 뒤 Firebase HTTP v1 메시지를 세 종류 각각 보냈다. 세 가지 모두 재로그인 없이 대상 경로를 열었다. `feedback`은 새 검증 약속의 제출 가능한 피드백 화면을 열었다. `level_input`과 `result`는 현재 통합 브랜치의 임시 화면을 열었다.

### #197 실제 화면 푸시 검증 (2026-12-12)

Kotlin `821aa98`을 Pixel 7 Pro(Android 14) 에뮬레이터에 설치하고 로컬 서버에 연결했다. Firebase HTTP v1으로 테스트 기기 하나에 `notification`과 `data.screen`, `data.appointment_id`를 함께 보냈다.

| `screen` | 확인한 화면 |
|---|---|
| `level_input` | 05 레벨 입력 |
| `result` | 06 결과 |
| `feedback` | 07-B 피드백 |

각 항목에서 전경 스낵바의 ‘보기’와 백그라운드 Android 알림을 눌러 같은 약속의 실제 화면이 열리는지 확인했다. 프로세스 종료 검증에서는 홈 키로 앱을 내린 뒤 `adb shell am kill com.kkulevel.kkulevel`로 종료하고, 발송 직전에 `adb shell pidof com.kkulevel.kkulevel`의 출력이 비었는지 확인했다. 알림을 누르면 저장된 세션으로 화면을 열었다. 알림을 허용한 기기의 서버 등록 수는 로그인 → 로그아웃 → 재로그인에서 1 → 0 → 1이었다.

디버그 빌드의 FCM 토큰이 필요하면 Android Studio에서 `KkuPushCoordinator.currentToken()`을 디버깅할 때 Firebase 토큰 조회 결과를 확인할 수 있다. 테스트 발송에 사용한 토큰은 이 문서나 GitHub에 남기지 않는다.

### 사진 교체 수정 후 재검증 (2026-12-11)

관리 화면에서 시작한 사진 교체는 카메라나 앨범에서 새 사진을 확정하면 바로 저장하고 사진 관리 화면으로 돌아간다. Pixel 7 Pro와 로컬 서버에서 두 진입점 모두 기존 사진 ID·레벨·슬롯과 사진 수를 유지하면서 서버 이미지가 바뀌는 것을 확인했다. 앨범 선택 취소 때는 기존 이미지가 유지됐고, 빈 슬롯에 새 사진을 등록할 때는 등록 화면에서 저장을 눌러야 사진이 추가됐다.

### #217 HEIC 등록과 06 결과 복귀 검증 (2026-12-12)

Kotlin `821aa98`, Android 14 에뮬레이터와 로컬 서버에서 실제 `.heic` 사진을 사용했다. 마이페이지의 08-A 빈 슬롯에서 앨범 사진을 선택하고 08-D에서 저장하자 Lv 1 칸에 사진이 표시됐다. 서버의 사진 응답에서 `image/jpeg`와 JPEG 파일 헤더를 확인했다.

Lv 4 결과가 나온 06 화면에서 ‘내 사진 등록하기’를 눌러 08-C·08-D를 거쳤다. 저장하면 같은 약속의 06으로 돌아왔고 등록한 사진이 표시됐다. 서버의 Lv 4 슬롯에서도 JPEG를 확인했다.

### 04-C 이동 연결 확인 (2026-12-11)

약속 생성·참여 성공 핸들러에서 `afterAppointmentEntry(id, entry)`를 부르면 권한 표시 여부를 판단한다. 권한 안내가 필요하면 같은 약속의 상세 화면에 04-C를 띄우고, 시트를 닫아도 상세 화면에 남는다. 권한 안내가 필요 없는 참여는 레벨 입력으로 이동한다.

단위 테스트로 생성·참여 이후 목적지를 검증했다. 에뮬레이터 계측 테스트에서 생성 성공을 재현해 바텀시트를 닫으면 상세 화면에 남고, 상세 화면에서 뒤로 가면 홈으로 돌아오는 것을 확인했다.

### #213 Android 알림 권한 검증 (2026-12-12)

Kotlin `821aa98`을 Android 14 에뮬레이터에 설치하고 로컬 서버에 연결했다. 설치의 권한 요청 이력을 초기화한 후 실제 약속을 생성했다. 상세 화면 위에 04-C 시트가 표시됐다. 별도 실행에서 ‘알림 켜기’를 눌러 Android 권한 팝업을 확인했고, ‘허용’ 후 약속 상세 화면에 남았다.

‘나중에’ 검증에서는 시트를 닫은 뒤 두 번째 약속을 생성했다. 새 약속 상세 화면 위에 시트가 다시 뜨지 않았다. 단위 테스트에서는 7일이 되기 직전에는 표시하지 않고, 7일에 도달하면 다시 표시할 수 있음을 확인했다.
