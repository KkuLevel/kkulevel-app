# 마이페이지 세션 연결 Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** #132 — 실제 닉네임을 표시하고 서버·기기·로컬 세션을 순서대로 종료한다.

**Architecture:** 기존 Riverpod 인증 데이터·세션을 shared/auth로 옮기고 이전 경로는 export로 유지한다. 사용자별 provider는 세션 사용자 id 변경 시 다시 계산한다. 마이페이지는 세션 로그아웃을 호출하고 중복 탭을 막는다.

**Tech Stack:** Flutter 3.50, Riverpod, Dio, go_router.

**Spec:** Issue #132, docs/auth-contract.md §4, app/docs/conventions.md.

## Constraints and review focus

- 다른 features 사이 import를 만들지 않는다. 인증 담당 브랜치는 병합하지 않는다.
- DELETE /devices → POST /auth/logout → 토큰·세션·캐시 초기화 순서를 지킨다.
- 서버 실패 시에도 로컬 로그아웃을 끝내고, 화면 이탈·중복 탭을 처리한다.
- 계정 변경 시 사진·약속·피드백·온보딩의 사용자 데이터가 남지 않는다.
- 사용자 API에 없는 프로필 사진 필드는 추가하지 않는다.

## Tasks

- [x] 최신 dev 격리 worktree와 기준선 확인: flutter test 182개 통과.
- [x] 마이페이지 닉네임, 로그아웃 순서·실패·중복 탭, 계정 전환 회귀 테스트를 추가하고 실패를 확인한다.
- [x] 인증 데이터·세션을 shared/auth로 이동하고 기존 경로 export를 유지한다.
- [x] 세션 종료와 마이페이지 UI를 연결하고 사용자별 provider의 세션 의존성을 추가한다.
- [x] 관련 테스트, flutter analyze, 전체 flutter test와 git diff --check를 실행한다. 정적 분석 문제 없음, 전체 195개 통과, 형식 검사 통과.
- [x] 인증 연결 브랜치와 변경 충돌 범위를 확인하고 결과를 보고한다.

## Review record

- 독립 리뷰에서 이전 사진 응답이 새 계정 상태를 덮어쓰는 경합과, 이전 로그아웃이 새 로그인 세션을 지우는 경합을 발견했다.
- 지연 응답 테스트에서 사진 새로고침·업로드·교체·이동의 상태 오염과 로그인 전이 경합을 RED로 재현했다. 저장소 동일성 확인과 로그아웃 완료 대기로 수정한 뒤 관련 테스트 13개가 통과했다.
- 사용자별 저장소를 로그인·로그아웃 때 invalidate하고 이를 watch하는 provider를 갱신한다. 온보딩 요약은 사용자 id 변경 시 초기화한다.
- `git merge-tree`로 `feature/105-app-api-connect`와의 병합을 검사했다. 기존 dev에도 pubspec.yaml·app_router_test.dart 충돌이 있으며, 이번 이동 때문에 auth_repository.dart·social_sign_in.dart·session_provider.dart 3개가 추가로 충돌한다. 인증 브랜치의 API 연결·가입·SDK 변경은 shared/auth로 옮겨 합쳐야 한다. 인증 브랜치 자체는 이 작업에 병합하지 않았다.
- 실제 서버·실기기 검증은 하지 않았다. 현재 dev의 기본 가짜 인증은 유지하며 실제 API 선택은 인증 연결 작업에 맡긴다.

## 후속 통합 (Issue #141)

초기 작업의 인증 브랜치 분리 제약은 당시 PR 범위였어요. 후속 사용자 요청으로 #141 인증 복구 브랜치를 병합해 shared/auth에 API·signup·소셜 SDK를 적용했고, 기존 로그아웃·계정 초기화 처리를 유지했어요. 최종 검증과 병합 순서는 `2026-11-30-auth-integration.md`를 따라요.
