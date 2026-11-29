import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'auth_user.dart';

/// 제공자 SDK 로그인으로 받은 값. 서버에 그대로 보내서 검증받아요.
///
/// [idToken]은 비밀값처럼 다뤄요. 화면·로그에 남기지 않아요.
class SocialCredential {
  const SocialCredential({required this.idToken, this.nonce});

  final String idToken;

  /// 서버가 ID Token의 `nonce` 클레임과 비교해요 (auth-contract §7, Q3).
  final String? nonce;
}

/// 사용자가 SDK 로그인 창을 닫았을 때. 에러 문구 없이 화면을 그대로 둬요.
class SocialSignInCancelled implements Exception {
  const SocialSignInCancelled();
}

/// 카카오·구글 SDK 로그인을 감싸요. 화면은 SDK를 직접 부르지 않아요.
abstract interface class SocialSignIn {
  /// 실패하면 [SocialSignInCancelled] 또는 다른 예외를 던져요.
  Future<SocialCredential> signIn(SocialProvider provider);
}

// TODO(sdk): kakao_flutter_sdk_user, google_sign_in을 붙이면 실제 구현으로 교체.
// - 카카오: OpenID Connect를 켜야 ID Token이 와요. 앱에는 네이티브 앱 키만 넣어요.
// - 구글: `serverClientId`(웹 클라이언트 ID)를 넣어야 서버용 ID Token이 와요.
// - nonce를 앱에서 만들면 `Random.secure()`를 써요.
final socialSignInProvider = Provider<SocialSignIn>(
  (ref) => const FakeSocialSignIn(),
);

/// SDK를 붙이기 전까지 쓰는 가짜 구현. 항상 성공해요.
class FakeSocialSignIn implements SocialSignIn {
  const FakeSocialSignIn();

  @override
  Future<SocialCredential> signIn(SocialProvider provider) async =>
      SocialCredential(idToken: 'fake-id-token-${provider.id}');
}
