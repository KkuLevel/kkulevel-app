import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/features/auth/data/auth_user.dart';
import 'package:kkulevel/features/auth/data/sdk_social_sign_in.dart';
import 'package:kkulevel/features/auth/data/social_sign_in.dart';

void main() {
  test('SDK가 받은 ID Token과 실제로 쓴 nonce를 서버로 보낼 값으로 돌려준다', () async {
    String? seenNonce;
    final signIn = SdkSocialSignIn(
      logins: {
        SocialProvider.kakao: (nonce) async {
          seenNonce = nonce;
          return (idToken: 'kakao-id-token', nonce: nonce);
        },
      },
      nonce: () => 'nonce-1',
    );

    final credential = await signIn.signIn(SocialProvider.kakao);

    expect(seenNonce, 'nonce-1');
    expect(credential.idToken, 'kakao-id-token');
    expect(credential.nonce, 'nonce-1');
  });

  test('SDK가 처음 정한 nonce를 다시 쓰면 그 nonce를 보낸다 (구글)', () async {
    final signIn = SdkSocialSignIn(
      logins: {
        SocialProvider.google: (_) async =>
            (idToken: 'google-id-token', nonce: 'first-nonce'),
      },
      nonce: () => 'second-nonce',
    );

    final credential = await signIn.signIn(SocialProvider.google);

    expect(credential.nonce, 'first-nonce');
  });

  test('키가 없는 제공자는 SocialSignInUnavailable', () async {
    final signIn = SdkSocialSignIn(logins: {});

    await expectLater(
      signIn.signIn(SocialProvider.google),
      throwsA(
        isA<SocialSignInUnavailable>().having(
          (e) => e.provider,
          'provider',
          SocialProvider.google,
        ),
      ),
    );
  });

  test('ID Token이 없으면(카카오 OpenID Connect 꺼짐 등) 실패한다', () async {
    final signIn = SdkSocialSignIn(
      logins: {
        SocialProvider.kakao: (nonce) async => (idToken: null, nonce: nonce),
      },
    );

    await expectLater(signIn.signIn(SocialProvider.kakao), throwsStateError);
  });

  test('사용자가 창을 닫으면 SocialSignInCancelled가 그대로 나간다', () async {
    final signIn = SdkSocialSignIn(
      logins: {
        SocialProvider.kakao: (_) async => throw const SocialSignInCancelled(),
      },
    );

    await expectLater(
      signIn.signIn(SocialProvider.kakao),
      throwsA(isA<SocialSignInCancelled>()),
    );
  });

  test('nonce는 매번 다른 43자 base64url 값이다', () {
    final a = SdkSocialSignIn.newNonce();
    final b = SdkSocialSignIn.newNonce();

    expect(a, isNot(b));
    expect(a, matches(RegExp(r'^[A-Za-z0-9_-]{43}$')));
  });
}
