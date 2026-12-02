import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/auth/data/auth_repository.dart';
import 'package:kkulevel/features/auth/data/auth_user.dart';
import 'package:kkulevel/features/auth/data/social_sign_in.dart';
import 'package:kkulevel/features/auth/widgets/terms_agree_row.dart';
import 'package:material_ui/material_ui.dart';

import '../test_app.dart';

class _SignupRepository implements AuthRepository {
  @override
  Future<void> logout() async {}

  _SignupRepository({this.error});

  final ApiException? error;
  final signups = <String>[];

  @override
  Future<AuthResult> signup({
    required String email,
    required String password,
    required String nickname,
  }) async {
    signups.add('$email/$nickname');
    if (error != null) throw error!;
    return AuthResult(
      accessToken: 'session-new',
      user: AuthUser(id: 10, nickname: nickname, onboarded: false, isNew: true),
    );
  }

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
  Future<AuthUser> updateNickname(String nickname) =>
      throw UnimplementedError();
}

void main() {
  const submitLabel = '가입하고 기준 착장 평가 시작';

  Finder field(String label) =>
      find.ancestor(of: find.text(label), matching: find.byType(Column)).first;

  Future<void> type(WidgetTester tester, String label, String value) async {
    final input = find.descendant(
      of: field(label),
      matching: find.byType(TextField),
    );
    await tester.ensureVisible(input);
    await tester.enterText(input, value);
    await tester.pump();
  }

  Future<void> fillValid(
    WidgetTester tester, {
    String email = 'new@example.com',
  }) async {
    await type(tester, '이메일', email);
    await type(tester, '비밀번호', 'abcd1234');
    await type(tester, '비밀번호 확인', 'abcd1234');
    await type(tester, '닉네임', '꾸밈초보');
    final agree = find.text(TermsAgreeRow.label);
    await tester.ensureVisible(agree);
    await tester.tap(agree);
    await tester.pump();
  }

  testWidgets('모든 칸과 약관 동의를 채워야 가입 버튼이 켜짐', (tester) async {
    await pumpTestApp(tester, start: AppRoute.signup);
    expect(isEnabled(tester, submitLabel), isFalse);

    await fillValid(tester);
    expect(isEnabled(tester, submitLabel), isTrue);
  });

  testWidgets('형식이 틀리면 칸 아래에 이유를 보여 줌', (tester) async {
    await pumpTestApp(tester, start: AppRoute.signup);

    await type(tester, '이메일', 'not-an-email');
    await type(tester, '비밀번호', 'abcdefgh');
    await type(tester, '비밀번호 확인', 'abcdefgx');
    await type(tester, '닉네임', '꾸');

    expect(find.text('이메일 형식을 확인해 주세요'), findsOneWidget);
    // 도움말과 같은 문구가 에러로 바뀌어요
    expect(find.text('8자 이상, 영문과 숫자를 섞어 주세요'), findsOneWidget);
    expect(find.text('비밀번호가 같지 않아요'), findsOneWidget);
    expect(find.text('2~10자로 입력해 주세요'), findsOneWidget);
    expect(isEnabled(tester, submitLabel), isFalse);
  });

  testWidgets('가입하면 토큰을 저장하고 02-0으로 감', (tester) async {
    final storage = InMemoryTokenStorage();
    final repo = _SignupRepository();
    final app = await pumpTestApp(
      tester,
      start: AppRoute.signup,
      tokenStorage: storage,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await fillValid(tester);
    await tapText(tester, submitLabel);

    expect(repo.signups, ['new@example.com/꾸밈초보']);
    expect(await storage.readToken(), 'session-new');
    expect(app.router.state.name, AppRoute.onboardingIntro.name);
  });

  testWidgets('이미 가입한 이메일이면 이메일 칸에 알려 줌', (tester) async {
    final repo = _SignupRepository(
      error: const ApiException(
        statusCode: 409,
        code: 'AUTH_EMAIL_TAKEN',
        message: 'email is already registered',
      ),
    );
    final app = await pumpTestApp(
      tester,
      start: AppRoute.signup,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await fillValid(tester);
    await tapText(tester, submitLabel);

    expect(find.text('이미 가입한 이메일이에요'), findsOneWidget);
    expect(app.router.state.name, AppRoute.signup.name);
    expect(isEnabled(tester, submitLabel), isFalse);
  });
}
