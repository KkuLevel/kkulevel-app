import 'dart:async';

import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/push/notification_prompt.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/appointment/appointment_repository.dart';
import '../../../shared/appointment/pending_invite_code_provider.dart';
import '../../../shared/widgets/widgets.dart';
import '../widgets/appointment_parts.dart';
import '../widgets/appointment_texts.dart';

/// 04-B 초대 수락 (코드 입장)
///
/// 초대 코드를 입력하면 약속을 미리 보여 주고 [참여] 또는 [거절]을 골라요.
/// 링크나 가입 흐름(02-9)에서 코드를 받아 오면 [initialCode]로 넘겨서 바로 미리보기를 띄워요.
class AppointmentJoinScreen extends ConsumerStatefulWidget {
  const AppointmentJoinScreen({super.key, this.initialCode});

  final String? initialCode;

  @override
  ConsumerState<AppointmentJoinScreen> createState() =>
      _AppointmentJoinScreenState();
}

class _AppointmentJoinScreenState extends ConsumerState<AppointmentJoinScreen> {
  late final _code = TextEditingController(text: widget.initialCode);
  InvitePreview? _preview;
  String? _codeError;
  var _loading = false;

  AppointmentRepository get _repo => ref.read(appointmentRepositoryProvider);

  @override
  void initState() {
    super.initState();
    if ((widget.initialCode ?? '').trim().isNotEmpty) {
      WidgetsBinding.instance.addPostFrameCallback((_) => _lookUp());
    }
  }

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  Future<void> _lookUp() async {
    final code = _code.text.trim();
    if (code.isEmpty) return;
    setState(() {
      _loading = true;
      _codeError = null;
    });
    try {
      final preview = await _repo.fetchInvite(code);
      if (mounted) setState(() => _preview = preview);
    } on ApiException catch (e) {
      if (!mounted) return;
      if (e.isUnauthorized) {
        ref.read(pendingInviteCodeProvider.notifier).remember(code);
        context.goRoute(AppRoute.login);
      } else {
        setState(() => _codeError = appointmentErrorText(e));
      }
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _join() async {
    setState(() => _loading = true);
    try {
      final joined = await _repo.join(_code.text.trim());
      refreshAppointments(ref, id: joined.id);
      // 첫 참여면 04-C를 거쳐 10으로 가요. 아니면 바로 05 레벨 입력 (뒤로 가면 10 상세)
      final ask = await ref.read(notificationPromptProvider).shouldAsk();
      if (!mounted) return;
      if (ask) {
        await goToAppointmentAfterJoin(context, ref, joined.id);
      } else {
        context.goRoute(
          AppRoute.levelInput,
          params: {'appointmentId': '${joined.id}'},
        );
      }
    } on ApiException catch (e) {
      if (mounted) {
        if (e.code == AppointmentErrorCode.scaleRequired) {
          ref.read(pendingInviteCodeProvider.notifier).remember(_code.text);
        }
        unawaited(showAppointmentError(context, e));
      }
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _decline(InvitePreview preview) async {
    setState(() => _loading = true);
    try {
      await _repo.decline(preview.id);
      if (mounted) context.goRoute(AppRoute.home);
    } on ApiException catch (e) {
      if (mounted) showAppointmentMessage(context, appointmentErrorText(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _close() {
    if (context.canPop()) {
      context.pop();
    } else {
      context.goRoute(AppRoute.home);
    }
  }

  @override
  Widget build(BuildContext context) {
    final preview = _preview;
    return Scaffold(
      appBar: AppBar(
        leading: IconButton(
          icon: const Icon(Icons.close),
          tooltip: '닫기',
          onPressed: _close,
        ),
        title: const Text('초대'),
        centerTitle: false,
      ),
      body: preview == null ? _codeStep() : _previewStep(preview),
    );
  }

  Widget _codeStep() {
    return Column(
      children: [
        Expanded(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.xxxl,
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text('초대 코드를 입력해 주세요', style: AppTextStyles.title),
                const SizedBox(height: AppSpacing.m),
                const Text(
                  '약속을 만든 사람에게 받은 6자리 코드예요',
                  style: AppTextStyles.body,
                ),
                const SizedBox(height: AppSpacing.xxxl),
                AppTextField(
                  label: '초대 코드',
                  hint: '예: K7Q2MX',
                  controller: _code,
                  errorText: _codeError,
                  autofocus: widget.initialCode == null,
                  maxLength: 16,
                  textInputAction: TextInputAction.done,
                  inputFormatters: [
                    FilteringTextInputFormatter.allow(RegExp('[a-zA-Z0-9]')),
                    _UpperCaseFormatter(),
                  ],
                  onChanged: (_) => setState(() => _codeError = null),
                  onSubmitted: (_) => _lookUp(),
                ),
              ],
            ),
          ),
        ),
        BottomActions(
          children: [
            AppPrimaryButton(
              label: '확인',
              isLoading: _loading,
              onPressed: _code.text.trim().isEmpty ? null : _lookUp,
            ),
          ],
        ),
      ],
    );
  }

  Widget _previewStep(InvitePreview preview) {
    final alreadyJoined = preview.myStatus == ParticipantStatus.joined;
    final notice = closedNotice(preview.status);
    return Column(
      children: [
        Expanded(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.xxxl,
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
            ),
            child: Column(
              children: [
                const CheckAvatar(checked: false, size: 60),
                const SizedBox(height: AppSpacing.xl),
                Text(
                  alreadyJoined ? '이미 참여 중인 약속이에요' : '약속에 초대받았어요',
                  style: AppTextStyles.title,
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: AppSpacing.xxl),
                AppCard(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(preview.title, style: AppTextStyles.subtitle),
                      const SizedBox(height: AppSpacing.l),
                      InfoRow(
                        label: '날짜',
                        value: formatAppointmentDateTime(preview.startsAt),
                      ),
                      if (preview.place != null)
                        InfoRow(label: '장소', value: preview.place!),
                      InfoRow(
                        label: '참여',
                        value: '${preview.participantCount}명',
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: AppSpacing.xl),
                Text(
                  notice ??
                      '참여하면 이 약속에 맞는 꾸밈 레벨을 알려 드려요.\n'
                          '누가 몇 점을 골랐는지는 서로 보이지 않아요.',
                  style: AppTextStyles.helper,
                  textAlign: TextAlign.center,
                ),
              ],
            ),
          ),
        ),
        BottomActions(
          children: [
            if (alreadyJoined)
              AppPrimaryButton(
                label: '약속 보기',
                onPressed: () => context.goRoute(
                  AppRoute.appointmentDetail,
                  params: {'appointmentId': '${preview.id}'},
                ),
              )
            else ...[
              AppPrimaryButton(
                label: '참여하고 레벨 입력',
                isLoading: _loading,
                onPressed: notice == null ? _join : null,
              ),
              AppSecondaryButton(
                label: notice == null ? '거절' : '홈으로',
                onPressed: _loading
                    ? null
                    : notice == null
                    ? () => _decline(preview)
                    : () => context.goRoute(AppRoute.home),
              ),
            ],
          ],
        ),
      ],
    );
  }
}

/// 초대 코드는 대문자로만 보여 줘요. 서버는 대소문자를 구분하지 않아요.
class _UpperCaseFormatter extends TextInputFormatter {
  @override
  TextEditingValue formatEditUpdate(
    TextEditingValue oldValue,
    TextEditingValue newValue,
  ) => newValue.copyWith(text: newValue.text.toUpperCase());
}
