import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_providers.dart';
import '../../core/push/push_service.dart';
import '../../core/router/app_route.dart';
import '../appointment/appointment_repository.dart';
import '../feedback/feedback_repository.dart';
import '../photo/photo_repository.dart';
import 'auth_repository.dart';
import 'auth_user.dart';
import 'social_sign_in.dart';

/// 지금 로그인한 사용자. 로그인 전이면 `null`.
///
/// 로그인에 성공하면 토큰을 [tokenStorageProvider]에 저장하고 상태를 바꿔요.
/// 화면은 반환된 [AuthUser]로 [routeAfterLogin]을 골라 이동해요.
final sessionProvider = NotifierProvider<SessionNotifier, Session?>(
  SessionNotifier.new,
);

class Session {
  const Session({required this.user, this.provider});

  final AuthUser user;

  /// 소셜 로그인으로 들어왔으면 그 제공자 (01-C "카카오로 가입 중" 배지).
  final SocialProvider? provider;

  Session copyWith({AuthUser? user}) =>
      Session(user: user ?? this.user, provider: provider);
}

class SessionNotifier extends Notifier<Session?> {
  AuthRepository get _repo => ref.read(authRepositoryProvider);
  Future<void>? _logoutFuture;

  @override
  Session? build() => null;

  /// 실패하면 [ApiException]을 그대로 던져요.
  Future<AuthUser> loginWithEmail({
    required String email,
    required String password,
  }) async {
    final result = await _repo.loginWithEmail(email: email, password: password);
    return _start(result, provider: null);
  }

  /// 01-B 이메일 가입. 닉네임·약관을 보내고 바로 로그인해요.
  Future<AuthUser> signup({
    required String email,
    required String password,
    required String nickname,
  }) async {
    final result = await _repo.signup(
      email: email,
      password: password,
      nickname: nickname,
    );
    return _start(result, provider: null);
  }

  /// SDK 로그인 → 서버 검증. 사용자가 창을 닫으면 [SocialSignInCancelled]를 던져요.
  Future<AuthUser> loginWithSocial(SocialProvider provider) async {
    final credential = await ref.read(socialSignInProvider).signIn(provider);
    final result = await _repo.loginWithSocial(provider, credential);
    return _start(result, provider: provider);
  }

  /// 01-C에서 닉네임을 저장해요.
  Future<AuthUser> updateNickname(String nickname) async {
    final current = state;
    final user = await _repo.updateNickname(nickname);
    if (!identical(state, current)) return user;
    state = current == null
        ? Session(user: user)
        : current.copyWith(user: user);
    return user;
  }

  /// 기기 해제는 서버 세션을 끝내기 전에 해요. 서버 오류여도 로컬 로그아웃은 완료해요.
  Future<void> logout() => _logoutFuture ??= _endSession().whenComplete(() {
    _logoutFuture = null;
  });

  Future<void> _endSession() async {
    final tokens = ref.read(tokenStorageProvider);
    final cache = ref.read(authImageCacheProvider);
    try {
      await ref.read(pushServiceProvider).unregister();
      await _repo.logout();
    } on ApiException catch (e) {
      debugPrint('auth: server logout failed (${e.code})');
    } finally {
      await tokens.deleteToken();
      state = null;
      _resetUserData();
      await cache.clear();
    }
  }

  /// 이 저장소를 watch하는 사진·약속·결과·피드백 provider도 함께 다시 계산해요.
  void _resetUserData() {
    ref.invalidate(photoRepositoryProvider);
    ref.invalidate(appointmentRepositoryProvider);
    ref.invalidate(feedbackRepositoryProvider);
  }

  Future<AuthUser> _start(
    AuthResult result, {
    required SocialProvider? provider,
  }) async {
    // 이전 로그아웃의 기기 해제·서버 호출·로컬 정리가 새 세션에 영향을 주지 않게 기다려요.
    await _logoutFuture;
    await ref.read(tokenStorageProvider).writeToken(result.accessToken);
    state = Session(user: result.user, provider: provider);
    _resetUserData();
    ref.invalidate(authImageHeadersProvider);
    // 이 기기의 FCM 토큰을 서버에 등록해요. 알림을 허용하지 않았으면 아무것도 안 하고, 실패해도 에러를 내지 않아요.
    await ref.read(pushServiceProvider).syncToken();
    return result.user;
  }
}

/// 로그인 직후 갈 화면 (auth-contract §4).
///
/// 닉네임이 없으면 `is_new`가 아니어도 01-C로 보내요. 처음 가입한 사람이 01-C를 끝내지 않고
/// 앱을 끄면 다음 로그인에는 `is_new=false`가 와서, `is_new`만 보면 닉네임·약관을 건너뛰게 돼요.
/// TODO(api): 약관 동의 기록(auth-contract Q5)이 생기면 그것도 같이 확인해요.
AppRoute routeAfterLogin(AuthUser user) {
  final hasNickname = user.nickname?.trim().isNotEmpty ?? false;
  if (user.isNew || !hasNickname) return AppRoute.nickname;
  if (!user.onboarded) return AppRoute.onboardingIntro;
  return AppRoute.home;
}
