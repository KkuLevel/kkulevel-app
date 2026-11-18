import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';
import '../../../core/router/app_route.dart';
import '../data/auth_repository.dart';
import '../data/auth_user.dart';
import '../data/social_sign_in.dart';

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

  /// SDK 로그인 → 서버 검증. 사용자가 창을 닫으면 [SocialSignInCancelled]를 던져요.
  Future<AuthUser> loginWithSocial(SocialProvider provider) async {
    final credential = await ref.read(socialSignInProvider).signIn(provider);
    final result = await _repo.loginWithSocial(provider, credential);
    return _start(result, provider: provider);
  }

  /// 01-C에서 닉네임을 저장해요.
  Future<AuthUser> updateNickname(String nickname) async {
    final user = await _repo.updateNickname(nickname);
    final current = state;
    state = current == null
        ? Session(user: user)
        : current.copyWith(user: user);
    return user;
  }

  Future<AuthUser> _start(
    AuthResult result, {
    required SocialProvider? provider,
  }) async {
    await ref.read(tokenStorageProvider).writeToken(result.accessToken);
    state = Session(user: result.user, provider: provider);
    return result.user;
  }
}

/// 로그인 직후 갈 화면 (auth-contract §4).
AppRoute routeAfterLogin(AuthUser user) {
  if (user.isNew) return AppRoute.nickname;
  if (!user.onboarded) return AppRoute.onboardingIntro;
  return AppRoute.home;
}
