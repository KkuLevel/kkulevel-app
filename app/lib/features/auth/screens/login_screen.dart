import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../../../shared/appointment/pending_invite_code_provider.dart';
import '../data/auth_user.dart';
import '../data/social_sign_in.dart';
import '../providers/session_provider.dart';
import '../widgets/provider_mark.dart';

/// 01-A 로그인
///
/// 이메일 로그인과 소셜 로그인(카카오, 구글)을 함께 둬요.
/// 성공하면 [routeAfterLogin]에 따라 01-C / 02-0 / 03으로 가요.
class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  static const _emailMethod = 'email';
  static final _emailPattern = RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$');

  final _email = TextEditingController();
  final _password = TextEditingController();

  /// 진행 중인 로그인 방법 (`'email'` 또는 [SocialProvider.id]). `null`이면 대기 중.
  String? _pending;
  String? _emailError;

  bool get _busy => _pending != null;

  bool get _canSubmitEmail =>
      !_busy && _email.text.trim().isNotEmpty && _password.text.isNotEmpty;

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _loginWithEmail() async {
    if (!_canSubmitEmail) return;
    final email = _email.text.trim();
    if (!_emailPattern.hasMatch(email)) {
      setState(() => _emailError = '이메일 형식을 확인해 주세요');
      return;
    }
    FocusScope.of(context).unfocus();
    await _run(
      _emailMethod,
      () => ref
          .read(sessionProvider.notifier)
          .loginWithEmail(email: email, password: _password.text),
    );
  }

  Future<void> _loginWithSocial(SocialProvider provider) => _run(
    provider.id,
    () => ref.read(sessionProvider.notifier).loginWithSocial(provider),
  );

  Future<void> _run(String method, Future<AuthUser> Function() login) async {
    setState(() {
      _pending = method;
      _emailError = null;
    });
    try {
      final user = await login();
      if (!mounted) return;
      final next = routeAfterLogin(user);
      final code = ref.read(pendingInviteCodeProvider);
      if (next == AppRoute.home && code != null) {
        ref.read(pendingInviteCodeProvider.notifier).clear();
        context.goNamed(
          AppRoute.appointmentJoin.name,
          queryParameters: {'code': code},
        );
      } else {
        context.goRoute(next);
      }
    } on SocialSignInCancelled {
      // 사용자가 로그인 창을 닫았어요. 아무것도 보여 주지 않아요.
    } on SocialSignInUnavailable catch (e) {
      // 이 빌드에 제공자 키가 없어요 (SocialKeys)
      _showError('${e.provider.label} 로그인은 준비 중이에요. 이메일로 로그인해 주세요');
    } on ApiException catch (e) {
      _showError(_errorText(e));
    } catch (_) {
      // SDK 오류 등. 내용은 사용자에게 보여 주지 않아요.
      _showError('로그인하지 못했어요. 잠시 후 다시 시도해 주세요');
    } finally {
      if (mounted) setState(() => _pending = null);
    }
  }

  String _errorText(ApiException e) => switch (e.code) {
    // TODO(api): 이메일 로그인은 유지해요. 실패 코드는 서버 auth API 구현 시 확정.
    'AUTH_INVALID_CREDENTIALS' => '이메일 또는 비밀번호가 맞지 않아요',
    'AUTH_ID_TOKEN_INVALID' => '로그인 정보를 확인하지 못했어요. 다시 시도해 주세요',
    'AUTH_PROVIDER_UNAVAILABLE' => '로그인 서비스에 연결할 수 없어요. 잠시 후 다시 시도해 주세요',
    'RATE_LIMITED' => '시도가 너무 많아요. 잠시 후 다시 시도해 주세요',
    ApiErrorCode.network || ApiErrorCode.timeout => '인터넷 연결을 확인해 주세요',
    _ => '잠시 후 다시 시도해 주세요',
  };

  void _showError(String text) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }

  void _showNotReady() => _showError('비밀번호 찾기는 아직 준비 중이에요');

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Stack(
          children: [
            Column(
              children: [
                Expanded(
                  child: SingleChildScrollView(
                    padding: const EdgeInsets.symmetric(
                      horizontal: AppSpacing.screenHorizontal,
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        const SizedBox(height: 28),
                        const _Brand(),
                        const SizedBox(height: 36),
                        AppTextField(
                          label: '이메일',
                          hint: 'name@example.com',
                          controller: _email,
                          errorText: _emailError,
                          enabled: !_busy,
                          keyboardType: TextInputType.emailAddress,
                          textInputAction: TextInputAction.next,
                          onChanged: (_) => setState(() => _emailError = null),
                        ),
                        const SizedBox(height: 14),
                        AppTextField(
                          label: '비밀번호',
                          hint: '비밀번호 입력',
                          controller: _password,
                          enabled: !_busy,
                          obscureText: true,
                          textInputAction: TextInputAction.done,
                          onChanged: (_) => setState(() {}),
                          onSubmitted: (_) => _loginWithEmail(),
                        ),
                        const SizedBox(height: AppSpacing.xxl),
                        AppPrimaryButton(
                          label: '로그인',
                          isLoading: _pending == _emailMethod,
                          onPressed: _canSubmitEmail ? _loginWithEmail : null,
                        ),
                        const SizedBox(height: AppSpacing.s),
                        Center(
                          child: TextButton(
                            onPressed: _busy ? null : _showNotReady,
                            style: TextButton.styleFrom(
                              foregroundColor: AppColors.textHelper,
                              textStyle: AppTextStyles.caption,
                              tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                              minimumSize: const Size(0, 32),
                            ),
                            child: const Text('비밀번호를 잊으셨나요?'),
                          ),
                        ),
                        const SizedBox(height: AppSpacing.xl),
                        const _OrDivider(),
                        const SizedBox(height: 18),
                        for (final provider in SocialProvider.values) ...[
                          AppSecondaryButton(
                            label: '${provider.label}로 계속하기',
                            icon: _pending == provider.id
                                ? const CircularProgressIndicator(
                                    strokeWidth: 2,
                                  )
                                : ProviderMark(provider: provider),
                            onPressed: _busy
                                ? null
                                : () => _loginWithSocial(provider),
                          ),
                          const SizedBox(height: 10),
                        ],
                        const SizedBox(height: AppSpacing.xxxl),
                      ],
                    ),
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.only(bottom: AppSpacing.l),
                  child: TextButton(
                    onPressed: _busy
                        ? null
                        : () => context.pushRoute(AppRoute.signup),
                    child: Text.rich(
                      TextSpan(
                        text: '아직 계정이 없나요?  ',
                        style: AppTextStyles.body.copyWith(
                          color: AppColors.textTertiary,
                        ),
                        children: [
                          TextSpan(
                            text: '회원가입',
                            style: AppTextStyles.body.copyWith(
                              color: AppColors.textPrimary,
                              fontWeight: FontWeight.w700,
                              decoration: TextDecoration.underline,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ],
            ),
            // 앱이 01-A에서 시작하니까 개발 메뉴로 가는 길을 debug 빌드에만 남겨 둬요.
            if (kDebugMode)
              Positioned(
                top: 0,
                right: AppSpacing.xs,
                child: IconButton(
                  tooltip: '개발 메뉴',
                  icon: const Icon(
                    Icons.widgets_outlined,
                    color: AppColors.textPlaceholder,
                  ),
                  onPressed: () => context.pushRoute(AppRoute.devMenu),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

/// 로고 + 앱 이름 + 한 줄 소개.
class _Brand extends StatelessWidget {
  const _Brand();

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        // TODO(design): 로고가 나오면 이미지로 교체.
        Container(
          width: 64,
          height: 64,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            gradient: const LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: AppColors.brandGradient,
            ),
            borderRadius: BorderRadius.circular(AppRadius.image),
          ),
          child: const Icon(
            Icons.checkroom,
            size: 32,
            color: AppColors.textPrimary,
          ),
        ),
        const SizedBox(height: 10),
        Text(
          '꾸레벨',
          textAlign: TextAlign.center,
          // Figma 01-A 앱 이름만 26이라 상수를 따로 두지 않았어요.
          style: AppTextStyles.headline.copyWith(fontSize: 26),
        ),
        const SizedBox(height: 10),
        const Text(
          '만나는 사람끼리 꾸밈 정도를 맞춰요',
          textAlign: TextAlign.center,
          style: AppTextStyles.body,
        ),
      ],
    );
  }
}

/// ─── 또는 ───
class _OrDivider extends StatelessWidget {
  const _OrDivider();

  @override
  Widget build(BuildContext context) {
    return const Row(
      children: [
        Expanded(child: Divider(color: AppColors.borderLight, height: 1)),
        Padding(
          padding: EdgeInsets.symmetric(horizontal: AppSpacing.l),
          child: Text('또는', style: AppTextStyles.helper),
        ),
        Expanded(child: Divider(color: AppColors.borderLight, height: 1)),
      ],
    );
  }
}
