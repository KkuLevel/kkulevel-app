import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_providers.dart';
import 'auth_user.dart';
import 'social_sign_in.dart';

/// auth API (`docs/auth-contract.md` §2). 화면은 `sessionProvider`를 거쳐서 써요.
abstract interface class AuthRepository {
  /// `POST /auth/login` (이메일 로그인).
  /// 이메일·소셜 로그인을 모두 지원해요. 공개 경로는 앱 #92와 서버 #79에 맞춰요.
  Future<AuthResult> loginWithEmail({
    required String email,
    required String password,
  });

  /// `POST /auth/oauth/{provider}` `{id_token, nonce}`
  Future<AuthResult> loginWithSocial(
    SocialProvider provider,
    SocialCredential credential,
  );

  /// `PATCH /users/me` `{nickname}` → 내 정보
  Future<AuthUser> updateNickname(String nickname);

  /// POST /auth/logout. 현재 서버 세션을 종료해요.
  Future<void> logout();
}

// TODO(api): 서버가 붙으면 `ApiAuthRepository(ref.watch(apiClientProvider))`로 교체.
final authRepositoryProvider = Provider<AuthRepository>(
  (ref) => FakeAuthRepository(),
);

/// 서버 auth API를 부르는 구현.
class ApiAuthRepository implements AuthRepository {
  ApiAuthRepository(this._api);

  final ApiClient _api;

  @override
  Future<void> logout() async {
    await _api.post('/auth/logout');
  }

  @override
  Future<AuthResult> loginWithEmail({
    required String email,
    required String password,
  }) async {
    final body = await _api.post(
      '/auth/login',
      data: {'email': email, 'password': password},
    );
    return ApiClient.parseObject(body, AuthResult.fromJson);
  }

  @override
  Future<AuthResult> loginWithSocial(
    SocialProvider provider,
    SocialCredential credential,
  ) async {
    final body = await _api.post(
      '/auth/oauth/${provider.id}',
      data: {'id_token': credential.idToken, 'nonce': ?credential.nonce},
    );
    return ApiClient.parseObject(body, AuthResult.fromJson);
  }

  @override
  Future<AuthUser> updateNickname(String nickname) async {
    // TODO(api): 약관 동의 기록 방식이 정해지면 같이 보내요 (auth-contract Q5).
    final body = await _api.patch('/users/me', data: {'nickname': nickname});
    return ApiClient.parseObject(body, AuthUser.fromJson);
  }
}

/// 서버가 없을 때 쓰는 가짜 구현. 흐름을 하나씩 확인할 수 있게 경로마다 결과를 다르게 줘요.
///
/// | 로그인 방법 | 결과 | 다음 화면 |
/// |---|---|---|
/// | 이메일 | 온보딩까지 끝난 사용자 | 03 홈 |
/// | 카카오 | 처음 가입한 사용자 (`is_new`) | 01-C 닉네임 설정 |
/// | 구글 | 가입했지만 온보딩 전 | 02-0 온보딩 안내 |
class FakeAuthRepository implements AuthRepository {
  static const _token = 'fake-session-token';

  @override
  Future<void> logout() async {}

  @override
  Future<AuthResult> loginWithEmail({
    required String email,
    required String password,
  }) async => const AuthResult(
    accessToken: _token,
    user: AuthUser(id: 1, nickname: '꾸밈초보', onboarded: true),
  );

  @override
  Future<AuthResult> loginWithSocial(
    SocialProvider provider,
    SocialCredential credential,
  ) async => AuthResult(
    accessToken: _token,
    user: switch (provider) {
      SocialProvider.kakao => const AuthUser(
        id: 2,
        onboarded: false,
        isNew: true,
      ),
      SocialProvider.google => const AuthUser(
        id: 3,
        nickname: '구글사용자',
        onboarded: false,
      ),
    },
  );

  @override
  Future<AuthUser> updateNickname(String nickname) async =>
      AuthUser(id: 2, nickname: nickname, onboarded: false);
}
