# 앱 인증 복구와 마이페이지 통합 검증

**Goal:** #141의 dev 누락 앱 커밋 4개를 복구하고 #133 세션 처리를 유지해요.
**Spec:** Issue #141, Issue #132, docs/auth-contract.md, app/docs/conventions.md.
**Method:** 기존 구현 병합과 충돌 해결. 새 기능·서버 변경·저장소 설정 변경은 범위 밖이에요.

## 순서와 검증
- [x] Task 1: 최신 dev에 feature/105-app-api-connect 병합. pubspec은 공유·소셜 의존성을 모두 유지하고 라우터 테스트는 shared 경로와 온보딩 가짜 저장소를 유지해요. analyze·전체 test·git diff --check로 검증해요.
- [x] Task 2: PR #133에 위 통합 브랜치를 병합. API·가입·소셜 SDK 코드는 shared/auth에 적용하고 호환 export를 유지해요. 로그아웃·계정 전환·초대 복귀 테스트와 전체 analyze/test, Android debug 빌드를 확인해요.
- [ ] Task 3: 별도 리뷰 후 필요한 수정과 회귀 테스트, 변경 기록·PR을 정리해요. dev 병합은 리뷰 뒤에 해요.

## 주의점
- auth 통합 PR은 Refs #141: 자동 브랜치 삭제 설정·원격 브랜치 정리는 별도로 남아요.
- 실제 소셜 로그인은 제공자 키가 필요해요. 키가 없는 빌드의 안내와 이메일 흐름을 우선 검증해요.
- PR #133이 인증 통합 브랜치를 포함하므로 인증 복구 PR부터 병합해야 해요.

## 검증 기록
- 인증 복구: flutter analyze 문제 없음, 전체 flutter test 201개 통과. 마이페이지 재평가 테스트가 API 기본값 변경으로 타임아웃되는 것을 확인한 뒤 FakeOnboardingRepository를 명시해 통과시켰어요.
- PR #133 통합 전 기준: 전체 flutter test 195개 통과.

- 통합 브랜치: flutter analyze 문제 없음, 전체 flutter test 217개 통과. Android APK 빌드 확인 중이에요.
- 통합 보완: 04-B의 SCALE_REQUIRED에서 코드 보관 호출을 추가했어요. 공유 초대 코드 provider는 첫 로그인까지 코드를 유지하고 기존 계정의 종료·전환 때 지워요. 코드 보관 누락과 로그아웃 후 잔존은 테스트 실패를 먼저 확인했어요. API 가입 → 새 세션 저장 → 기기 등록 → 마이페이지 닉네임 → 로그아웃도 HTTP 경계만 대체해 검증했어요.
- 운영: #138까지 포함한 Deploy 46364012024 성공, HTTPS health 200/UP 확인.
