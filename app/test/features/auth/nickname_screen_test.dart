import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/auth/data/auth_repository.dart';
import 'package:kkulevel/features/auth/data/auth_user.dart';
import 'package:kkulevel/features/auth/data/social_sign_in.dart';
import 'package:kkulevel/features/auth/providers/session_provider.dart';
import 'package:material_ui/material_ui.dart';

import '../test_app.dart';

class _RecordingAuthRepository implements AuthRepository {
  @override
  Future<void> logout() async {}

  final nicknames = <String>[];

  @override
  Future<AuthResult> loginWithEmail({
    required String email,
    required String password,
  }) => throw UnimplementedError();

  @override
  Future<AuthResult> loginWithSocial(
    SocialProvider provider,
    SocialCredential credential,
  ) => throw UnimplementedError();

  @override
  Future<AuthResult> signup({
    required String email,
    required String password,
    required String nickname,
  }) => throw UnimplementedError();

  @override
  Future<AuthUser> updateNickname(String nickname) async {
    nicknames.add(nickname);
    return AuthUser(id: 2, nickname: nickname, onboarded: false);
  }
}

void main() {
  Finder agree() => find.text('(필수) 서비스 이용약관 및 개인정보 처리방침 동의');

  testWidgets('닉네임 2~10자 + 약관 동의를 다 해야 [다음]이 켜짐', (tester) async {
    await pumpTestApp(tester, start: AppRoute.nickname);
    expect(isEnabled(tester, '다음'), isFalse);

    await tester.enterText(find.byType(TextField), '꾸');
    await tester.pump();
    expect(find.text('2~10자로 입력해 주세요'), findsOneWidget);

    await tester.enterText(find.byType(TextField), '꾸밈초보');
    await tester.pump();
    expect(find.text('2~10자로 입력해 주세요'), findsNothing);
    expect(isEnabled(tester, '다음'), isFalse);

    await tester.tap(agree());
    await tester.pump();
    expect(isEnabled(tester, '다음'), isTrue);

    await tester.tap(agree());
    await tester.pump();
    expect(isEnabled(tester, '다음'), isFalse);
  });

  testWidgets('11자 이상은 입력되지 않음', (tester) async {
    await pumpTestApp(tester, start: AppRoute.nickname);

    await tester.enterText(find.byType(TextField), '가나다라마바사아자차카');
    await tester.pump();

    final field = tester.widget<TextField>(find.byType(TextField));
    expect(field.controller!.text.characters.length, 10);
  });

  testWidgets('[다음] → 닉네임 저장(앞뒤 공백 제거) → 02-0', (tester) async {
    final repo = _RecordingAuthRepository();
    final app = await pumpTestApp(
      tester,
      start: AppRoute.nickname,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await tester.enterText(find.byType(TextField), '  꾸밈초보 ');
    await tester.tap(agree());
    await tester.pump();
    await tapText(tester, '다음');

    expect(repo.nicknames, ['꾸밈초보']);
    expect(app.container.read(sessionProvider)?.user.nickname, '꾸밈초보');
    expect(app.router.state.name, AppRoute.onboardingIntro.name);
  });

  testWidgets('소셜 로그인 없이 열면 제공자 배지를 숨김', (tester) async {
    await pumpTestApp(tester, start: AppRoute.nickname);
    expect(find.textContaining('가입 중'), findsNothing);
  });

  testWidgets('뒤로 가기로 01-A에 돌아가지 않고 안내만 보여 줌', (tester) async {
    final app = await pumpTestApp(tester, start: AppRoute.nickname);

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();

    expect(app.router.state.name, AppRoute.nickname.name);
    expect(find.text('닉네임을 정하고 약관에 동의하면 다음으로 넘어가요'), findsOneWidget);
  });

  testWidgets('예상하지 못한 오류가 나도 안내를 보여 주고 다시 누를 수 있음', (tester) async {
    await pumpTestApp(
      tester,
      start: AppRoute.nickname,
      overrides: [
        authRepositoryProvider.overrideWithValue(_BrokenAuthRepository()),
      ],
    );

    await tester.enterText(find.byType(TextField), '꾸밈초보');
    await tester.tap(agree());
    await tester.pump();
    await tapText(tester, '다음');

    expect(find.text('저장하지 못했어요. 잠시 후 다시 시도해 주세요'), findsOneWidget);
    expect(isEnabled(tester, '다음'), isTrue);
  });
}

/// 응답 형식이 달라서 모델 변환에서 터지는 상황을 흉내 내요.
class _BrokenAuthRepository extends _RecordingAuthRepository {
  @override
  Future<AuthUser> updateNickname(String nickname) async => throw TypeError();
}
