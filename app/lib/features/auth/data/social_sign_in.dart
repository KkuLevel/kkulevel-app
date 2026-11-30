import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'auth_user.dart';
import 'sdk_social_sign_in.dart';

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

/// 이 빌드에 제공자 키가 없어서 그 로그인을 쓸 수 없을 때 (`--dart-define`, 아래 [SocialKeys]).
class SocialSignInUnavailable implements Exception {
  const SocialSignInUnavailable(this.provider);

  final SocialProvider provider;
}

/// 카카오·구글 SDK 로그인을 감싸요. 화면은 SDK를 직접 부르지 않아요.
abstract interface class SocialSignIn {
  /// 실패하면 [SocialSignInCancelled], [SocialSignInUnavailable] 또는 다른 예외를 던져요.
  Future<SocialCredential> signIn(SocialProvider provider);
}

/// 제공자 키. 모두 앱에 들어가도 되는 공개 값이에요 (secret 아님). 빌드할 때 `--dart-define`으로 넣어요.
///
/// ```
/// flutter run \
///   --dart-define=KAKAO_NATIVE_APP_KEY=<카카오 네이티브 앱 키> \
///   --dart-define=GOOGLE_SERVER_CLIENT_ID=<구글 웹 클라이언트 ID> \
///   --dart-define=GOOGLE_IOS_CLIENT_ID=<구글 iOS 클라이언트 ID, iOS만>
/// ```
/// 카카오 키는 Android 매니페스트와 iOS URL scheme에도 들어가요 (`app/docs/social-login.md`).
abstract final class SocialKeys {
  static const kakaoNativeAppKey = String.fromEnvironment(
    'KAKAO_NATIVE_APP_KEY',
  );

  /// 서버가 ID Token의 `aud`로 확인하는 값 (서버 env `GOOGLE_CLIENT_IDS`와 같아야 해요).
  static const googleServerClientId = String.fromEnvironment(
    'GOOGLE_SERVER_CLIENT_ID',
  );
  static const googleIosClientId = String.fromEnvironment(
    'GOOGLE_IOS_CLIENT_ID',
  );
}

/// `--dart-define=FAKE_AUTH=true`면 SDK 없이 가짜 ID Token을 써요 (가짜 auth repository와 같이).
const _useFakeAuth = bool.fromEnvironment('FAKE_AUTH');

final socialSignInProvider = Provider<SocialSignIn>(
  (ref) => _useFakeAuth ? const FakeSocialSignIn() : SdkSocialSignIn.platform(),
);

/// SDK 없이 화면을 확인할 때 쓰는 가짜 구현. 항상 성공해요.
class FakeSocialSignIn implements SocialSignIn {
  const FakeSocialSignIn();

  @override
  Future<SocialCredential> signIn(SocialProvider provider) async =>
      SocialCredential(idToken: 'fake-id-token-${provider.id}');
}
