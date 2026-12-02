import 'dart:convert';
import 'dart:math';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:kakao_flutter_sdk_user/kakao_flutter_sdk_user.dart';

import 'auth_user.dart';
import 'social_sign_in.dart';

/// 제공자 SDK 한 번의 로그인. 받은 ID Token과 실제로 SDK에 넘긴 nonce를 돌려줘요.
/// 사용자가 닫으면 [SocialSignInCancelled]를 던져요.
typedef ProviderLogin = Future<({String? idToken, String nonce})> Function(
  String nonce,
);

/// 카카오·구글 SDK로 ID Token을 받아요 (CLAUDE.md §5, auth-contract §7).
///
/// - nonce는 로그인마다 `Random.secure()`로 만들어 SDK와 서버에 같이 보내요. 서버가 ID Token의 `nonce`와 비교해요.
/// - 키가 없는 제공자는 [SocialSignInUnavailable]을 던져요 (화면이 "준비 중"으로 안내).
/// - ID Token은 로그에 남기지 않아요.
class SdkSocialSignIn implements SocialSignIn {
  SdkSocialSignIn({required this.logins, String Function()? nonce})
    : _nonce = nonce ?? newNonce;

  /// 실제 SDK를 쓰는 구현. 키가 비어 있는 제공자는 빠져요.
  factory SdkSocialSignIn.platform() => SdkSocialSignIn(
    logins: {
      if (SocialKeys.kakaoNativeAppKey.isNotEmpty)
        SocialProvider.kakao: _KakaoLogin(SocialKeys.kakaoNativeAppKey).call,
      if (SocialKeys.googleServerClientId.isNotEmpty)
        SocialProvider.google: _GoogleLogin(
          serverClientId: SocialKeys.googleServerClientId,
          iosClientId: SocialKeys.googleIosClientId,
        ).call,
    },
  );

  /// 제공자별 SDK 로그인. 없는 제공자는 키가 없는 거예요.
  final Map<SocialProvider, ProviderLogin> logins;
  final String Function() _nonce;

  @override
  Future<SocialCredential> signIn(SocialProvider provider) async {
    final login = logins[provider];
    if (login == null) throw SocialSignInUnavailable(provider);
    final result = await login(_nonce());
    final idToken = result.idToken;
    if (idToken == null || idToken.isEmpty) {
      // 카카오는 콘솔에서 OpenID Connect를 켜야 ID Token이 와요
      throw StateError('${provider.id} did not return an id token');
    }
    return SocialCredential(idToken: idToken, nonce: result.nonce);
  }

  /// 32바이트 난수를 base64url로 (패딩 없이).
  @visibleForTesting
  static String newNonce() {
    final random = Random.secure();
    final bytes = List<int>.generate(32, (_) => random.nextInt(256));
    return base64UrlEncode(bytes).replaceAll('=', '');
  }
}

/// 카카오톡이 있으면 카카오톡으로, 없거나 카카오톡 로그인이 실패하면 카카오계정(웹)으로 로그인해요.
class _KakaoLogin {
  _KakaoLogin(this.nativeAppKey);

  final String nativeAppKey;
  bool _initialized = false;

  Future<({String? idToken, String nonce})> call(String nonce) async =>
      (idToken: await _login(nonce), nonce: nonce);

  Future<String?> _login(String nonce) async {
    if (!_initialized) {
      KakaoSdk.init(nativeAppKey: nativeAppKey);
      _initialized = true;
    }
    try {
      if (await isKakaoTalkInstalled()) {
        try {
          return (await UserApi.instance.loginWithKakaoTalk(nonce: nonce))
              .idToken;
        } on PlatformException catch (e) {
          if (_isCancel(e)) rethrow;
          // 카카오톡에 연결된 계정이 없는 경우 등은 카카오계정 로그인으로 이어가요
        }
      }
      return (await UserApi.instance.loginWithKakaoAccount(nonce: nonce))
          .idToken;
    } on PlatformException catch (e) {
      if (_isCancel(e)) throw const SocialSignInCancelled();
      rethrow;
    }
  }

  static bool _isCancel(PlatformException e) => e.code == 'CANCELED';
}

/// google_sign_in 7: `initialize`는 앱에서 한 번만 불러요. 그래서 구글 nonce는 첫 로그인 때 정한 값을
/// 앱이 켜져 있는 동안 같이 써요 (서버는 요청의 nonce와 ID Token의 nonce가 같은지만 봐요).
class _GoogleLogin {
  _GoogleLogin({required this.serverClientId, required this.iosClientId});

  final String serverClientId;
  final String iosClientId;
  String? _initializedNonce;

  Future<({String? idToken, String nonce})> call(String nonce) async {
    final signIn = GoogleSignIn.instance;
    final usedNonce = _initializedNonce ?? nonce;
    if (_initializedNonce == null) {
      await signIn.initialize(
        clientId:
            defaultTargetPlatform == TargetPlatform.iOS &&
                iosClientId.isNotEmpty
            ? iosClientId
            : null,
        serverClientId: serverClientId,
        nonce: nonce,
      );
      _initializedNonce = nonce;
    }
    try {
      final account = await signIn.authenticate();
      return (idToken: account.authentication.idToken, nonce: usedNonce);
    } on GoogleSignInException catch (e) {
      if (e.code == GoogleSignInExceptionCode.canceled) {
        throw const SocialSignInCancelled();
      }
      rethrow;
    }
  }
}
