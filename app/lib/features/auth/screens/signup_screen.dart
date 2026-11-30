import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../providers/session_provider.dart';
import '../widgets/terms_agree_row.dart';

/// 01-B 회원가입 (이메일)
///
/// 이메일, 비밀번호(8자 이상, 영문과 숫자), 비밀번호 확인, 닉네임(2~10자), 필수 약관 동의를 받고
/// 가입하면 바로 로그인한 상태로 02-0 온보딩 안내로 가요.
class SignupScreen extends ConsumerStatefulWidget {
  const SignupScreen({super.key});

  @override
  ConsumerState<SignupScreen> createState() => _SignupScreenState();
}

class _SignupScreenState extends ConsumerState<SignupScreen> {
  static final _emailPattern = RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$');
  static final _letter = RegExp('[A-Za-z]');
  static final _digit = RegExp('[0-9]');

  final _email = TextEditingController();
  final _password = TextEditingController();
  final _passwordConfirm = TextEditingController();
  final _nickname = TextEditingController();
  bool _agreed = false;
  bool _saving = false;

  /// 서버가 알려 준 이메일 에러 (이미 가입한 이메일). 이메일을 고치면 지워요.
  String? _emailTaken;

  String get _emailValue => _email.text.trim();
  String get _nicknameValue => _nickname.text.trim();

  String? get _emailError {
    if (_emailTaken != null) return _emailTaken;
    if (_emailValue.isEmpty || _emailPattern.hasMatch(_emailValue)) return null;
    return '이메일 형식을 확인해 주세요';
  }

  bool get _passwordValid {
    final p = _password.text;
    return p.length >= 8 &&
        p.length <= 64 &&
        _letter.hasMatch(p) &&
        _digit.hasMatch(p);
  }

  String? get _passwordError =>
      _password.text.isEmpty || _passwordValid ? null : '8자 이상, 영문과 숫자를 섞어 주세요';

  String? get _confirmError =>
      _passwordConfirm.text.isEmpty || _passwordConfirm.text == _password.text
      ? null
      : '비밀번호가 같지 않아요';

  bool get _nicknameValid {
    final length = _nicknameValue.characters.length;
    return length >= 2 && length <= 10;
  }

  String? get _nicknameError =>
      _nicknameValue.isEmpty || _nicknameValid ? null : '2~10자로 입력해 주세요';

  bool get _canSubmit =>
      !_saving &&
      _emailPattern.hasMatch(_emailValue) &&
      _emailTaken == null &&
      _passwordValid &&
      _passwordConfirm.text == _password.text &&
      _nicknameValid &&
      _agreed;

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    _passwordConfirm.dispose();
    _nickname.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_canSubmit) return;
    FocusScope.of(context).unfocus();
    setState(() => _saving = true);
    try {
      await ref
          .read(sessionProvider.notifier)
          .signup(
            email: _emailValue,
            password: _password.text,
            nickname: _nicknameValue,
          );
      if (!mounted) return;
      context.goRoute(AppRoute.onboardingIntro);
    } on ApiException catch (e) {
      if (e.code == 'AUTH_EMAIL_TAKEN') {
        if (mounted) setState(() => _emailTaken = '이미 가입한 이메일이에요');
        return;
      }
      _showMessage(switch (e.code) {
        ApiErrorCode.network || ApiErrorCode.timeout => '인터넷 연결을 확인해 주세요',
        _ => '가입하지 못했어요. 잠시 후 다시 시도해 주세요',
      });
    } catch (_) {
      _showMessage('가입하지 못했어요. 잠시 후 다시 시도해 주세요');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  void _showMessage(String text) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        toolbarHeight: 52,
        centerTitle: false,
        titleSpacing: 0,
        title: Text(
          AppRoute.signup.title,
          style: AppTextStyles.subtitle.copyWith(fontSize: 17),
        ),
      ),
      body: SafeArea(
        top: false,
        child: Column(
          children: [
            Expanded(
              child: SingleChildScrollView(
                padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.screenHorizontal,
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const SizedBox(height: AppSpacing.l),
                    const Text('계정을 만들어 주세요', style: AppTextStyles.title),
                    const SizedBox(height: AppSpacing.s),
                    const Text(
                      '가입 후 기준 착장 평가(약 1분)가 이어져요',
                      style: AppTextStyles.body,
                    ),
                    const SizedBox(height: 28),
                    AppTextField(
                      label: '이메일',
                      hint: 'name@example.com',
                      controller: _email,
                      errorText: _emailError,
                      enabled: !_saving,
                      keyboardType: TextInputType.emailAddress,
                      textInputAction: TextInputAction.next,
                      maxLength: 320,
                      onChanged: (_) => setState(() => _emailTaken = null),
                    ),
                    const SizedBox(height: 18),
                    AppTextField(
                      label: '비밀번호',
                      hint: '비밀번호 입력',
                      helper: '8자 이상, 영문과 숫자를 섞어 주세요',
                      errorText: _passwordError,
                      controller: _password,
                      enabled: !_saving,
                      obscureText: true,
                      maxLength: 64,
                      textInputAction: TextInputAction.next,
                      onChanged: (_) => setState(() {}),
                    ),
                    const SizedBox(height: 18),
                    AppTextField(
                      label: '비밀번호 확인',
                      hint: '한 번 더 입력',
                      errorText: _confirmError,
                      controller: _passwordConfirm,
                      enabled: !_saving,
                      obscureText: true,
                      maxLength: 64,
                      textInputAction: TextInputAction.next,
                      onChanged: (_) => setState(() {}),
                    ),
                    const SizedBox(height: 18),
                    AppTextField(
                      label: '닉네임',
                      hint: '예: 꾸밈초보',
                      helper: '약속에 초대된 친구에게 보이는 이름이에요 (2~10자)',
                      errorText: _nicknameError,
                      controller: _nickname,
                      enabled: !_saving,
                      maxLength: 10,
                      textInputAction: TextInputAction.done,
                      onChanged: (_) => setState(() {}),
                      onSubmitted: (_) => _submit(),
                    ),
                    const SizedBox(height: 22),
                    TermsAgreeRow(
                      value: _agreed,
                      onChanged: _saving
                          ? null
                          : (v) => setState(() => _agreed = v),
                    ),
                    const SizedBox(height: AppSpacing.xxxl),
                  ],
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(
                AppSpacing.screenHorizontal,
                AppSpacing.l,
                AppSpacing.screenHorizontal,
                AppSpacing.screenBottom,
              ),
              child: AppPrimaryButton(
                label: '가입하고 기준 착장 평가 시작',
                isLoading: _saving,
                onPressed: _canSubmit ? _submit : null,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
