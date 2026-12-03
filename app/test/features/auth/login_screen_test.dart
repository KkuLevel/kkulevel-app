import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/auth/data/auth_repository.dart';
import 'package:kkulevel/features/auth/data/auth_user.dart';
import 'package:kkulevel/features/auth/data/sdk_social_sign_in.dart';
import 'package:kkulevel/features/auth/data/social_sign_in.dart';
import 'package:material_ui/material_ui.dart';

import '../test_app.dart';

/// 정해진 사용자를 돌려주고 호출을 기록하는 repository.
class _ScriptedAuthRepository implements AuthRepository {
  @override
  Future<void> logout() async {}

  _ScriptedAuthRepository({this.user, this.error});

  final AuthUser? user;
  final ApiException? error;
  final calls = <String>[];

  Future<AuthResult> _result(String call) async {
    calls.add(call);
    if (error != null) throw error!;
    return AuthResult(accessToken: 'session-1', user: user!);
  }

  @override
  Future<AuthResult> loginWithEmail({
    required String email,
    required String password,
  }) => _result('email:$email');

  @override
  Future<AuthResult> loginWithSocial(
    SocialProvider provider,
    SocialCredential credential,
  ) => _result('social:${provider.id}:${credential.idToken}');

  @override
  Future<AuthResult> signup({
    required String email,
    required String password,
    required String nickname,
  }) => _result('signup:$email');

  @override
  Future<AuthUser> updateNickname(String nickname) async =>
      user!.copyWith(nickname: nickname);
}

class _CancelledSignIn implements SocialSignIn {
  @override
  Future<SocialCredential> signIn(SocialProvider provider) =>
      Future.error(const SocialSignInCancelled());
}

const _onboarded = AuthUser(id: 1, nickname: '준엽', onboarded: true);
const _newUser = AuthUser(id: 2, onboarded: false, isNew: true);
const _notOnboarded = AuthUser(id: 3, nickname: '준엽', onboarded: false);

void main() {
  Future<void> fillEmailForm(
    WidgetTester tester, {
    String email = 'me@example.com',
    String password = 'pw1234',
  }) async {
    await tester.enterText(find.byType(TextField).at(0), email);
    await tester.enterText(find.byType(TextField).at(1), password);
    await tester.pump();
  }

  testWidgets('Figma 01-A 요소: 이메일 폼, 소셜 버튼 2개, 회원가입 링크', (tester) async {
    await pumpTestApp(tester, start: AppRoute.login);

    expect(find.text('꾸레벨'), findsOneWidget);
    expect(find.text('이메일'), findsOneWidget);
    expect(find.text('비밀번호'), findsOneWidget);
    expect(find.text('카카오로 계속하기'), findsOneWidget);
    expect(find.text('Google로 계속하기'), findsOneWidget);
    expect(find.text('Apple로 계속하기'), findsNothing);
    expect(find.textContaining('회원가입'), findsOneWidget);
  });

  testWidgets('이메일과 비밀번호를 다 넣어야 로그인 버튼이 켜짐', (tester) async {
    await pumpTestApp(tester, start: AppRoute.login);
    expect(isEnabled(tester, '로그인'), isFalse);

    await tester.enterText(find.byType(TextField).at(0), 'me@example.com');
    await tester.pump();
    expect(isEnabled(tester, '로그인'), isFalse);

    await tester.enterText(find.byType(TextField).at(1), 'pw');
    await tester.pump();
    expect(isEnabled(tester, '로그인'), isTrue);
  });

  testWidgets('이메일 형식이 틀리면 요청을 보내지 않고 에러 문구', (tester) async {
    final repo = _ScriptedAuthRepository(user: _onboarded);
    await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await fillEmailForm(tester, email: 'not-an-email');
    await tapText(tester, '로그인');

    expect(find.text('이메일 형식을 확인해 주세요'), findsOneWidget);
    expect(repo.calls, isEmpty);
  });

  testWidgets('이메일 로그인 성공 → 토큰 저장, 온보딩 끝난 사용자는 03 홈', (tester) async {
    final storage = InMemoryTokenStorage();
    final repo = _ScriptedAuthRepository(user: _onboarded);
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      tokenStorage: storage,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await fillEmailForm(tester);
    await tapText(tester, '로그인');

    expect(repo.calls, ['email:me@example.com']);
    expect(await storage.readToken(), 'session-1');
    expect(app.router.state.name, AppRoute.home.name);
  });

  testWidgets('로그인 실패 → 안내 문구, 화면 그대로', (tester) async {
    final repo = _ScriptedAuthRepository(
      error: const ApiException(
        statusCode: 401,
        code: 'AUTH_INVALID_CREDENTIALS',
        message: 'bad credentials',
      ),
    );
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await fillEmailForm(tester);
    await tapText(tester, '로그인');

    expect(find.text('이메일 또는 비밀번호가 맞지 않아요'), findsOneWidget);
    expect(app.router.state.name, AppRoute.login.name);
  });

  testWidgets('카카오로 처음 가입 → 01-C, "카카오로 가입 중" 배지', (tester) async {
    final repo = _ScriptedAuthRepository(user: _newUser);
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await tapText(tester, '카카오로 계속하기');

    expect(repo.calls, ['social:kakao:fake-id-token-kakao']);
    expect(app.router.state.name, AppRoute.nickname.name);
    expect(find.text('카카오로 가입 중'), findsOneWidget);
  });

  testWidgets('구글 로그인, 온보딩 전 사용자 → 02-0', (tester) async {
    final repo = _ScriptedAuthRepository(user: _notOnboarded);
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await tapText(tester, 'Google로 계속하기');

    expect(app.router.state.name, AppRoute.onboardingIntro.name);
  });

  testWidgets('is_new가 아니어도 닉네임이 없으면 01-C (첫 가입 때 01-C를 끝내지 않은 사람)', (
    tester,
  ) async {
    final repo = _ScriptedAuthRepository(
      user: const AuthUser(id: 4, onboarded: false),
    );
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [authRepositoryProvider.overrideWithValue(repo)],
    );

    await tapText(tester, '카카오로 계속하기');

    expect(app.router.state.name, AppRoute.nickname.name);
  });

  testWidgets('소셜 로그인 창을 닫으면 서버에 보내지 않고 에러도 없음', (tester) async {
    final repo = _ScriptedAuthRepository(user: _onboarded);
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [
        authRepositoryProvider.overrideWithValue(repo),
        socialSignInProvider.overrideWithValue(_CancelledSignIn()),
      ],
    );

    await tapText(tester, '카카오로 계속하기');

    expect(repo.calls, isEmpty);
    expect(find.byType(SnackBar), findsNothing);
    expect(app.router.state.name, AppRoute.login.name);
    expect(isEnabled(tester, '카카오로 계속하기'), isTrue);
  });

  testWidgets('키가 없는 소셜 로그인은 준비 중이라고 안내하고 서버에 보내지 않음', (tester) async {
    final repo = _ScriptedAuthRepository(user: _onboarded);
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      overrides: [
        authRepositoryProvider.overrideWithValue(repo),
        socialSignInProvider.overrideWithValue(SdkSocialSignIn(logins: {})),
      ],
    );

    await tapText(tester, 'Google로 계속하기');

    expect(repo.calls, isEmpty);
    expect(find.text('Google 로그인은 준비 중이에요. 이메일로 로그인해 주세요'), findsOneWidget);
    expect(app.router.state.name, AppRoute.login.name);
  });

  testWidgets('회원가입 링크 → 01-B', (tester) async {
    final app = await pumpTestApp(tester, start: AppRoute.login);

    final link = find.textContaining('회원가입');
    await tester.ensureVisible(link);
    await tester.tap(link);
    await tester.pumpAndSettle();

    expect(app.router.state.name, AppRoute.signup.name);
  });
}
