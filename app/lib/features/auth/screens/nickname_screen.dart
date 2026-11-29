import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../data/auth_user.dart';
import '../providers/session_provider.dart';
import '../widgets/provider_mark.dart';

/// 01-C 닉네임 설정 (소셜 로그인으로 처음 가입한 사람만 거쳐요)
///
/// 닉네임(2~10자)과 필수 약관 동의를 받고 02-0 온보딩 안내로 보내요.
class NicknameScreen extends ConsumerStatefulWidget {
  const NicknameScreen({super.key});

  static const minLength = 2;
  static const maxLength = 10;

  @override
  ConsumerState<NicknameScreen> createState() => _NicknameScreenState();
}

class _NicknameScreenState extends ConsumerState<NicknameScreen> {
  final _controller = TextEditingController();
  bool _agreed = false;
  bool _saving = false;

  String get _nickname => _controller.text.trim();

  int get _length => _nickname.characters.length;

  bool get _validLength =>
      _length >= NicknameScreen.minLength &&
      _length <= NicknameScreen.maxLength;

  bool get _canSubmit => _validLength && _agreed && !_saving;

  /// 한 글자만 쓴 상태일 때만 에러를 보여 줘요. 비어 있으면 도움말 그대로.
  String? get _errorText => _nickname.isNotEmpty && !_validLength
      ? '${NicknameScreen.minLength}~${NicknameScreen.maxLength}자로 입력해 주세요'
      : null;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_canSubmit) return;
    FocusScope.of(context).unfocus();
    setState(() => _saving = true);
    try {
      await ref.read(sessionProvider.notifier).updateNickname(_nickname);
      if (!mounted) return;
      context.goRoute(AppRoute.onboardingIntro);
    } on ApiException catch (e) {
      _showMessage(switch (e.code) {
        'VALIDATION_FAILED' => '사용할 수 없는 닉네임이에요. 다른 닉네임을 입력해 주세요',
        ApiErrorCode.network || ApiErrorCode.timeout => '인터넷 연결을 확인해 주세요',
        _ => '저장하지 못했어요. 잠시 후 다시 시도해 주세요',
      });
    } catch (_) {
      // 예상하지 못한 응답(형식이 다른 JSON 등). 버튼만 다시 켜지고 아무 안내가 없으면 멈춘 것처럼 보여요.
      _showMessage('저장하지 못했어요. 잠시 후 다시 시도해 주세요');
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
    final provider = ref.watch(sessionProvider)?.provider;
    // 로그인(세션 저장)은 이미 끝났어요. 뒤로 가서 01-A에 남으면 닉네임·약관 없이 멈추니까 막아요.
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) _showMessage('닉네임을 정하고 약관에 동의하면 다음으로 넘어가요');
      },
      child: _buildScaffold(provider),
    );
  }

  Widget _buildScaffold(SocialProvider? provider) {
    return Scaffold(
      body: SafeArea(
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
                    const SizedBox(height: 40),
                    if (provider != null) ...[
                      _ProviderBadge(provider: provider),
                      const SizedBox(height: AppSpacing.l),
                    ],
                    const Text('닉네임만 정하면 끝나요', style: AppTextStyles.title),
                    const SizedBox(height: AppSpacing.s),
                    const Text(
                      '약속에 초대된 친구에게 이 이름으로 보여요',
                      style: AppTextStyles.body,
                    ),
                    const SizedBox(height: 28),
                    AppTextField(
                      label: '닉네임',
                      hint: '예: 꾸밈초보',
                      helper: '2~10자, 나중에 마이페이지에서 바꿀 수 있어요',
                      errorText: _errorText,
                      controller: _controller,
                      enabled: !_saving,
                      maxLength: NicknameScreen.maxLength,
                      textInputAction: TextInputAction.done,
                      onChanged: (_) => setState(() {}),
                      onSubmitted: (_) => _submit(),
                    ),
                    const SizedBox(height: 22),
                    _AgreeRow(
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
                label: '다음',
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

/// "카카오로 가입 중" 배지.
class _ProviderBadge extends StatelessWidget {
  const _ProviderBadge({required this.provider});

  final SocialProvider provider;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        color: AppColors.chipBackground,
        borderRadius: BorderRadius.circular(AppRadius.badge),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(
          horizontal: 10,
          vertical: AppSpacing.xs,
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            ProviderMark(provider: provider, size: 12),
            const SizedBox(width: AppSpacing.s),
            Text(
              '${provider.label}로 가입 중',
              style: AppTextStyles.badge.copyWith(
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// (필수) 약관 동의 체크. 글자를 눌러도 체크돼요.
class _AgreeRow extends StatelessWidget {
  const _AgreeRow({required this.value, required this.onChanged});

  final bool value;
  final ValueChanged<bool>? onChanged;

  @override
  Widget build(BuildContext context) {
    // TODO(legal): 약관·개인정보 처리방침 전문 보기 링크 추가 (auth-contract Q5).
    return InkWell(
      onTap: onChanged == null ? null : () => onChanged!(!value),
      borderRadius: BorderRadius.circular(AppRadius.badge),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: AppSpacing.xs),
        child: Row(
          children: [
            SizedBox.square(
              dimension: 20,
              child: Checkbox(
                value: value,
                onChanged: onChanged == null
                    ? null
                    : (v) => onChanged!(v ?? false),
                activeColor: AppColors.primary,
                side: const BorderSide(
                  color: AppColors.textDisabled,
                  width: 1.5,
                ),
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(4),
                ),
                materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                visualDensity: VisualDensity.compact,
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                '(필수) 서비스 이용약관 및 개인정보 처리방침 동의',
                style: AppTextStyles.caption.copyWith(
                  color: AppColors.textSecondary,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
