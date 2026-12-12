# FCM 설정과 Android 검증 기록

> 관련 Issue: #69 · 확인일: 2026-11-28, 2026-11-30 KST

## 2026-11-30 운영 VM 설정과 에뮬레이터 재검증

- 검증 대상은 사용자와 맞춰 Android 에뮬레이터(Pixel_7_Pro)로 정했어요. 실기기 검증과 구분해 기록해요.
- GitHub Deploy 실행 `46265305806`은 `Start containers`에서 `PUBLIC_IP` 누락으로 실패했어요. VM에 접속해 확인하니 `/opt/kkulevel/infra/.env` 자체가 없었어요.
- VM의 `infra/env.example`에서 `.env`를 만들고 실제 고정 IP를 `PUBLIC_IP`에 넣었어요. `.env` 권한은 `600`이며 `docker compose config --quiet`가 통과했어요.
- 같은 점검에서 `/opt/kkulevel/secrets/`는 비어 있었어요. 사용자가 DB 초기 비밀번호 파일 2개를 VM 안에서 생성한 뒤, 승인받은 FCM 서비스 계정 키를 `/opt/kkulevel/secrets/fcm-service-account.json`에 배치했어요. 세 파일은 `deploy:deploy`, `644`이고 상위 secrets 폴더는 `700`이에요. 컨테이너의 nonroot 사용자가 bind mount된 파일을 읽는 구성이에요.
- 기존 로컬 FCM 키와 Android 설정의 `project_id`는 모두 `kkulevel-d4610`이며 앱 패키지도 `com.kkulevel.kkulevel`로 일치해요. 키는 Git에 추가하지 않았어요.
- 최초 파일 전송은 브라우저 SSH 인증 실패로 완료되지 않았고 재접속 뒤 전송에 성공했어요. 업로드 임시 파일은 목적 경로로 이동했어요. 파일 선택기의 자동 미리보기에 키 원문이 도구 출력으로 포함되어 사용자에게 알렸고, 같은 날 아래 기록처럼 키를 교체했어요. 키 원문은 문서·Issue·PR에 복사하지 않아요.
- 기존 Nginx가 80번 포트에서 중단된 FastAPI(`127.0.0.1:8000`)로 프록시하고 있어 Caddy 시작을 막았어요. 해당 Nginx를 중지·자동 시작 해제하고 Compose의 postgres·app·proxy를 시작했어요.
- Caddy는 Let's Encrypt 인증서 발급에 성공했지만 SNI 없이 IP로 접속하면 TLS 연결이 실패했어요. Docker NAT 뒤의 인증서 선택을 맞추려고 `default_sni {$PUBLIC_IP}`를 추가하고 `caddy validate`와 `caddy reload`를 통과했어요. 변경 뒤 외부 `curl https://<고정 IP>/actuator/health`는 인증서 검증을 통과해 HTTP 502를 받았어요. HTTPS 자체의 복구와 앱 정상 상태는 구분해요. 옵션 의미는 [Caddy 공식 문서](https://caddyserver.com/docs/caddyfile/options#default-sni)를 참고해요.
- 앱 시작 로그에서 `2026-11-30T02:15:20+09:00 FCM push sender is enabled`를 확인했어요. 그러나 운영에서 문서를 끈 뒤 `OpenApiConfig`의 `ObjectMapperProvider` 의존성을 해결하지 못해 앱이 재시작 중이에요. 원인은 #136, 수정은 PR #137이며 검토·병합·재배포가 필요해요. 이 활성화 로그만으로 운영 앱이 정상이라고 보지 않아요.
- Pixel_7_Pro(Android 14/API 34) 부팅과 ADB 연결 뒤 최신 앱을 debug 빌드·설치하고 알림 권한을 허용했어요. 당시 Flutter 앱의 `FAKE_APPOINTMENTS`, `FAKE_PHOTOS`, `FAKE_FEEDBACK`를 사용했어요.
- 기존 서버의 실제 `FcmPushSender` 클래스를 로컬의 임시 Java 호출 도구로 실행했어요. FCM 결과는 `sent=1, invalid=0`이고 에뮬레이터 OS에서 해당 앱의 알림 기록 1건을 확인했어요. 키·기기 토큰은 출력하지 않고, 토큰은 권한이 제한된 임시 파일로 읽었어요. 운영 VM의 `NotifyService`를 통한 발송 검증은 아니에요.

사용자가 이번 알림을 직접 탭한 뒤 '을지로 저녁'의 Lv 4 결과 화면(06)이 열리는 것을 확인했어요. 화면 데이터는 가짜 저장소에서 읽었어요. 운영 앱 정상 기동·실제 로그인 기반 토큰 등록·실제 약속 결과 발송은 아직 검증하지 않았어요. 현재 dev에는 auth·onboarding API가 없으므로 해당 구현도 dev에 반영돼야 해요. #69는 이 남은 검증을 완료하기 전에는 닫지 않아요.

### 같은 날 FCM 키 교체

- 사용자 계정으로 인증한 Cloud Shell에서 기존 키(`59c88402…`)가 `DISABLED: True`이고 사용자가 새로 발급한 키(`35f0ccdbde…`)가 활성 상태임을 확인했어요. 서비스 계정 자체는 그대로 사용하며 기존 키는 삭제하지 않고 비활성화 상태로 남겼어요.
- 새 JSON의 프로젝트·서비스 계정·키 식별자만 확인한 뒤 로컬 `server/secrets/fcm-service-account.json`을 원자적으로 교체하고 권한 `600`을 유지했어요.
- 원문 미리보기를 피하려고 권한 `600`인 압축 전송 파일을 만들어 승인된 VM에 업로드했어요. VM에서도 원문 출력 없이 계정과 키 식별자를 검사한 뒤 기존 secrets 파일을 교체했어요. 전송용 파일은 로컬·VM 양쪽에서 정리했어요.
- 파일 교체 뒤 `docker compose up -d --no-deps --no-build --force-recreate app`으로 앱 컨테이너를 재생성했어요. 새 컨테이너의 FCM 읽기 전용 마운트 원본이 교체된 파일인 것과 새 시작 로그의 발송기 활성화를 확인했어요. 기존 운영 시작 오류 #136은 별개로 남아 있어 운영 앱 정상 기동을 뜻하지는 않아요.
- 새 Java 프로세스에서 교체된 키로 기존 `FcmPushSender`를 실행해 다시 `sent=1, invalid=0`을 확인했어요. 에뮬레이터 OS에도 꾸레벨 알림 1건이 생성됐어요. 이 재검증은 새 키 인증·실제 FCM 전송·OS 수신을 확인하며, 운영 `NotifyService`나 실제 약속 데이터를 통한 검증은 아니에요. 작업용 기기 토큰 임시 파일도 정리했어요.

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
| 앱 실행 | 당시 Flutter 앱의 debug 빌드·설치·실행 성공 (`flutter run`) |
| 알림 권한 | 테스트 앱의 `POST_NOTIFICATIONS` 허용 |
| Firebase 초기화 | 기존 Android `google-services.json` 사용 |
| 토큰 | 에뮬레이터의 실제 FCM 토큰 발급 확인. 토큰은 저장소·PR에 기록하지 않았어요 |
| 서버 | 격리된 로컬 PostgreSQL과 #90 브랜치의 실제 `NotifyService`·`FcmPushSender` 사용 |
| 발송기 | 시작 로그 `FCM push sender is enabled` 확인 |
| 실제 발송 | 12:19 KST, `recipients=1, tokens=1, sent=1, invalid=0` |
| 수신 | 앱의 Firebase 메시지 수신 로그 확인 |
| 탭 이동 | 사용자가 백그라운드 알림을 탭한 뒤 ‘을지로 저녁’의 Lv 4 결과 화면으로 이동한 것을 확인했어요 |

앱(당시 Flutter)은 `FAKE_APPOINTMENTS`, `FAKE_PHOTOS`, `FAKE_FEEDBACK`를 사용했어요. 실제 FCM 전송과 알림 탭의 `screen=result`, `appointment_id=3` 라우팅을 확인했고, 결과 화면 데이터는 가짜 저장소에서 읽었어요. 실제 로그인·약속 생성·결과 계산의 전체 흐름을 검증한 기록은 아니에요.

로컬 검증에서는 임시 서버 사본에 수동 발송 진입점을 두고 기존 `DeviceTokenService.register`와 `NotifyService.send`를 호출했어요. 이 진입점·테스트 DB·인증용 테스트 값은 운영 코드나 PR에 포함하지 않았어요.

## 재확인 순서

1. Google Play 서비스를 포함한 Android 기기/에뮬레이터에서 앱을 실행하고 알림을 허용해요.
2. 앱(`push/KkuPush.kt`의 `KkuPushCoordinator.sync`)은 로그인한 뒤 알림을 허용한 기기에서만 FCM 토큰을 `POST /devices`로 등록하고, 토큰을 로그에 남기지 않아요. 그래서 로그인 후 서버 DB의 `device_tokens`에 이 사용자의 행이 생겼는지로 확인해요. 토큰 값은 Issue에 붙이지 않아요.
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

Android 앱으로 이관하면서 iOS 앱이 저장소에서 빠졌어요. 아래는 iOS 앱을 다시 만들 때 필요한 항목이에요. 당시에도 iOS Firebase 설정과 Push Notifications 서명 구성은 없었어요. 이번 검증 환경에는 전체 Xcode도 없어 iOS 검증은 하지 않았어요.

- [ ] 같은 Firebase 프로젝트에 번들 ID `com.kkulevel.kkulevel`로 iOS 앱 등록
- [ ] 실제 `GoogleService-Info.plist`를 Runner 타깃과 Resources에 포함
- [ ] Apple Developer 팀·프로비저닝과 Push Notifications capability/entitlement 설정
- [ ] Remote notifications 등 필요한 백그라운드 capability 설정
- [ ] Firebase에 APNs 인증 키 연결
- [ ] APNs 토큰 준비 후 FCM 토큰 발급·수신·탭 검증

설정 기준은 [Firebase Apple 플랫폼 FCM 시작하기](https://firebase.google.com/docs/cloud-messaging/ios/get-started)를 따라요. APNs 키와 서버 서비스 계정 키는 저장소에 넣지 않아요.
