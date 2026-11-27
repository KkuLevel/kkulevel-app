/// 로그인한 사용자 (`docs/auth-contract.md` §2).
///
/// `POST /auth/oauth/{provider}` 응답의 `user`, `GET /users/me` 응답에서 만들어요.
class AuthUser {
  const AuthUser({
    required this.id,
    required this.onboarded,
    this.nickname,
    this.isNew = false,
  });

  factory AuthUser.fromJson(Map<String, dynamic> json) => AuthUser(
    id: json['id'] as int,
    nickname: json['nickname'] as String?,
    onboarded: json['onboarded'] as bool? ?? false,
    // `GET /users/me`에는 `is_new`가 없어요.
    isNew: json['is_new'] as bool? ?? false,
  );

  // TODO(api): `users.id` 타입이 정해지면 맞춰요 (auth-contract Q6).
  final int id;

  /// 처음 가입하면 없을 수 있어요.
  final String? nickname;

  /// 온보딩 평가와 스케일 학습이 끝났는지.
  final bool onboarded;

  /// 이번 로그인에서 계정이 처음 만들어졌는지 (→ 01-C 닉네임 설정).
  final bool isNew;

  AuthUser copyWith({String? nickname, bool? onboarded, bool? isNew}) =>
      AuthUser(
        id: id,
        nickname: nickname ?? this.nickname,
        onboarded: onboarded ?? this.onboarded,
        isNew: isNew ?? this.isNew,
      );
}

/// 로그인 응답 `{access_token, token_type, user}`.
///
/// [accessToken]은 서버 세션 ID예요. 저장만 하고 화면이나 로그에 남기지 않아요.
class AuthResult {
  const AuthResult({required this.accessToken, required this.user});

  factory AuthResult.fromJson(Map<String, dynamic> json) => AuthResult(
    accessToken: json['access_token'] as String,
    user: AuthUser.fromJson(Map<String, dynamic>.from(json['user'] as Map)),
  );

  final String accessToken;
  final AuthUser user;
}

/// 소셜 로그인 제공자. [id]는 `POST /auth/oauth/{provider}`의 경로 값이에요.
enum SocialProvider {
  kakao('kakao', '카카오'),
  google('google', 'Google');

  // TODO(auth): Apple은 나중에 추가 (CLAUDE.md §5).

  const SocialProvider(this.id, this.label);

  final String id;

  /// 화면에 보이는 이름 ("카카오로 계속하기", "카카오로 가입 중").
  final String label;
}
