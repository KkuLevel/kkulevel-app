# FCM 설정과 Android 검증 기록

> 관련 Issue: #69 · 확인일: 2026-11-28 KST

## 프로젝트와 키

- Android Firebase 프로젝트는 `kkulevel-d4610`, 앱 패키지는 `com.kkulevel.kkulevel`이에요. VM의 GCP 프로젝트 이름(`kkulevel`)과 구분해요.
- 서버는 `FCM_CREDENTIALS_PATH`에 지정한 서비스 계정 파일을 읽어요. 이번 검증에서는 `server/secrets/fcm-service-account.json`의 기존 프로젝트 사본을 사용했어요.
- 파일이 정상적으로 읽히면 시작 로그에 `FCM push sender is enabled`가 나와요. 이 로그만으로 발송·수신 성공까지 확인되는 것은 아니에요.
- 파일이 없으면 `LoggingPushSender`로 전환돼 실제 FCM을 보내지 않아요. 환경 변수는 파일이 **서버 프로세스 안에서 보이는 경로**를 가리켜야 해요.
- 키는 Git에 넣지 않아요. `server/.gitignore`의 `/secrets/` 규칙을 유지하고 `git check-ignore`와 `git ls-files`로 제외·미추적 상태를 확인해요. 파일 권한은 `600`으로 제한해요.

## 2026-11-28 Android 에뮬레이터 검증

| 항목 | 확인 결과 |
|---|---|
| 환경 | Pixel_7_Pro, Android API 34, Google Play 서비스가 설치된 이미지 |
| 앱 실행 | `flutter run` debug 빌드·설치·실행 성공 |
| 알림 권한 | 테스트 앱의 `POST_NOTIFICATIONS` 허용 |
| Firebase 초기화 | 기존 Android `google-services.json` 사용 |
| 토큰 | 에뮬레이터의 실제 FCM 토큰 발급 확인. 토큰은 저장소·PR에 기록하지 않았어요 |
| 서버 | 격리된 로컬 PostgreSQL과 #90 브랜치의 실제 `NotifyService`·`FcmPushSender` 사용 |
| 발송기 | 시작 로그 `FCM push sender is enabled` 확인 |
| 실제 발송 | 12:19 KST, `recipients=1, tokens=1, sent=1, invalid=0` |
| 수신 | 앱의 Firebase 메시지 수신 로그 확인 |
| 탭 이동 | 사용자가 백그라운드 알림을 탭한 뒤 ‘을지로 저녁’의 Lv 4 결과 화면으로 이동한 것을 확인했어요 |

앱은 `FAKE_APPOINTMENTS`, `FAKE_PHOTOS`, `FAKE_FEEDBACK`를 사용했어요. 실제 FCM 전송과 알림 탭의 `screen=result`, `appointment_id=3` 라우팅을 확인했고, 결과 화면 데이터는 가짜 저장소에서 읽었어요. 실제 로그인·약속 생성·결과 계산의 전체 흐름을 검증한 기록은 아니에요.

로컬 검증에서는 임시 서버 사본에 수동 발송 진입점을 두고 기존 `DeviceTokenService.register`와 `NotifyService.send`를 호출했어요. 이 진입점·테스트 DB·인증용 테스트 값은 운영 코드나 PR에 포함하지 않았어요.

## 재확인 순서

1. Google Play 서비스를 포함한 Android 기기/에뮬레이터에서 앱을 실행하고 알림을 허용해요.
2. 개발 메뉴의 ‘FCM 토큰’을 확인해요. 로그인하지 않아도 토큰 발급은 가능하지만, `POST /devices`로 사용자와 연결하려면 앱의 인증 토큰이 있어야 해요.
3. 실행 중인 서버가 올바른 프로젝트의 키를 읽고 있는지와 발송기 활성화 로그를 확인해요. 키·기기 토큰·전체 환경 변수는 로그나 Issue에 붙이지 않아요.
4. 앱을 백그라운드로 보내고 `NotificationContent.Result`를 발송해요. 서버는 기록 커밋 이후 FCM으로 `notification`과 `data`를 함께 보내요.
5. 서버의 `sent` 결과, 기기 수신, 알림 탭 후 대상 약속의 06 화면을 각각 확인해요. 서버의 `sent=1`만으로 화면 이동까지 성공했다고 보지 않아요.
6. 통합 환경에서는 실제 로그인 후 기기 토큰 등록 → 실제 약속 결과 생성 → 결과 푸시 → 해당 약속 결과 화면으로 같은 검사를 반복해요. 앱이 종료된 상태의 알림 탭과 포그라운드 안내도 별도로 확인해요.

## 운영 VM에 남은 확인

이번에는 운영 VM에 접속하거나 설정을 변경하지 않았어요. 배포 담당자와 아래 항목을 확인한 뒤 #69의 운영 검증을 마무리해요.

- [ ] 실제 서버 서비스/컨테이너와 HTTPS API 주소
- [ ] VM의 키 위치, 실행 사용자 읽기 권한, 컨테이너의 읽기 전용 마운트
- [ ] 마운트 내부 경로와 일치하는 `FCM_CREDENTIALS_PATH`
- [ ] 서버 시작 시 발송기 활성화 로그
- [ ] 실제 사용자 로그인·기기 등록·약속 결과를 통한 푸시와 06 진입

## iOS에 남은 설정

현재 저장소에는 iOS Firebase 설정과 Push Notifications 서명 구성이 없어요. 이번 검증 환경에는 전체 Xcode도 없어 iOS 검증은 하지 않았어요.

- [ ] 같은 Firebase 프로젝트에 번들 ID `com.kkulevel.kkulevel`로 iOS 앱 등록
- [ ] 실제 `GoogleService-Info.plist`를 Runner 타깃과 Resources에 포함
- [ ] Apple Developer 팀·프로비저닝과 Push Notifications capability/entitlement 설정
- [ ] Remote notifications 등 필요한 백그라운드 capability 설정
- [ ] Firebase에 APNs 인증 키 연결
- [ ] APNs 토큰 준비 후 FCM 토큰 발급·수신·탭 검증

설정 기준은 [Firebase Flutter FCM 시작하기](https://firebase.google.com/docs/cloud-messaging/flutter/get-started)를 따라요. APNs 키와 서버 서비스 계정 키는 저장소에 넣지 않아요.
