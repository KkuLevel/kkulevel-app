import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/widgets/widgets.dart';

/// 서버 컬럼 길이와 같아요 (#52 `V7__create_appointments.sql`).
const _titleMaxLength = 50;
const _placeMaxLength = 100;

/// 약속 이름·날짜·시간·장소 입력 (04 생성, 10 수정).
///
/// 이름과 일시는 필수, 장소는 선택이에요 (A-2). 다 채워야 버튼이 켜져요.
/// [onSubmit]이 끝날 때까지 버튼에 스피너를 보여 줘요. 실패 처리는 [onSubmit] 안에서 해요.
class AppointmentForm extends StatefulWidget {
  const AppointmentForm({
    super.key,
    required this.submitLabel,
    required this.onSubmit,
    this.initialTitle,
    this.initialStartsAt,
    this.initialPlace,
    this.now,
  });

  final String submitLabel;
  final Future<void> Function(String title, DateTime startsAt, String? place)
  onSubmit;
  final String? initialTitle;
  final DateTime? initialStartsAt;
  final String? initialPlace;

  /// 테스트에서 오늘 날짜를 고정할 때 써요.
  final DateTime? now;

  @override
  State<AppointmentForm> createState() => _AppointmentFormState();
}

class _AppointmentFormState extends State<AppointmentForm> {
  late final _title = TextEditingController(text: widget.initialTitle);
  late final _place = TextEditingController(text: widget.initialPlace);
  late DateTime? _date = widget.initialStartsAt?.toLocal();
  late TimeOfDay? _time = widget.initialStartsAt == null
      ? null
      : TimeOfDay.fromDateTime(widget.initialStartsAt!.toLocal());
  var _submitting = false;

  @override
  void dispose() {
    _title.dispose();
    _place.dispose();
    super.dispose();
  }

  bool get _ready =>
      _title.text.trim().isNotEmpty && _date != null && _time != null;

  Future<void> _pickDate() async {
    final today = widget.now ?? DateTime.now();
    final first = DateTime(today.year, today.month, today.day);
    final initial = _date ?? first;
    final picked = await showDatePicker(
      context: context,
      initialDate: initial.isBefore(first) ? first : initial,
      // 지난 약속을 고치는 경우에도 원래 날짜를 고를 수 있게 해요
      firstDate: initial.isBefore(first) ? initial : first,
      lastDate: first.add(const Duration(days: 365)),
      helpText: '날짜 선택',
      cancelText: '취소',
      confirmText: '확인',
    );
    if (picked != null) setState(() => _date = picked);
  }

  Future<void> _pickTime() async {
    final picked = await showTimePicker(
      context: context,
      initialTime: _time ?? const TimeOfDay(hour: 12, minute: 0),
      helpText: '시간 선택',
      cancelText: '취소',
      confirmText: '확인',
    );
    if (picked != null) setState(() => _time = picked);
  }

  Future<void> _submit() async {
    final date = _date;
    final time = _time;
    if (!_ready || date == null || time == null) return;
    setState(() => _submitting = true);
    try {
      await widget.onSubmit(
        _title.text.trim(),
        DateTime(date.year, date.month, date.day, time.hour, time.minute),
        _place.text.trim().isEmpty ? null : _place.text.trim(),
      );
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final date = _date;
    final time = _time;
    return Column(
      children: [
        Expanded(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                AppTextField(
                  label: '약속 이름',
                  hint: '예: 토요일 성수 브런치',
                  controller: _title,
                  maxLength: _titleMaxLength,
                  textInputAction: TextInputAction.next,
                  onChanged: (_) => setState(() {}),
                ),
                const SizedBox(height: AppSpacing.xxl),
                Row(
                  children: [
                    Expanded(
                      child: _PickerField(
                        label: '날짜',
                        hint: '날짜 선택',
                        value: date == null
                            ? null
                            : formatAppointmentDate(date),
                        onTap: _pickDate,
                      ),
                    ),
                    const SizedBox(width: AppSpacing.m),
                    Expanded(
                      child: _PickerField(
                        label: '시간',
                        hint: '시간 선택',
                        value: time == null
                            ? null
                            : formatAppointmentTime(
                                DateTime(2000, 1, 1, time.hour, time.minute),
                              ),
                        onTap: _pickTime,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: AppSpacing.xxl),
                AppTextField(
                  label: '장소 (선택)',
                  hint: '예: 성수역 3번 출구',
                  controller: _place,
                  maxLength: _placeMaxLength,
                  textInputAction: TextInputAction.done,
                ),
              ],
            ),
          ),
        ),
        SafeArea(
          top: false,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.m,
              AppSpacing.screenHorizontal,
              AppSpacing.screenBottom,
            ),
            child: AppPrimaryButton(
              label: widget.submitLabel,
              isLoading: _submitting,
              onPressed: _ready ? _submit : null,
            ),
          ),
        ),
      ],
    );
  }
}

/// 입력칸처럼 생긴 선택 칸. 누르면 날짜·시간 선택창을 띄워요.
class _PickerField extends StatelessWidget {
  const _PickerField({
    required this.label,
    required this.hint,
    required this.value,
    required this.onTap,
  });

  final String label;
  final String hint;
  final String? value;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label, style: AppTextStyles.label),
        const SizedBox(height: AppSpacing.s),
        Semantics(
          button: true,
          label: '$label ${value ?? '선택 안 함'}',
          child: Material(
            color: AppColors.surface,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(AppRadius.input),
              side: const BorderSide(color: AppColors.border),
            ),
            clipBehavior: Clip.antiAlias,
            child: InkWell(
              onTap: onTap,
              child: Container(
                height: AppSizes.inputHeight,
                alignment: Alignment.centerLeft,
                padding: const EdgeInsets.symmetric(horizontal: AppSpacing.xl),
                child: Text(
                  value ?? hint,
                  style: value == null
                      ? AppTextStyles.input.copyWith(
                          color: AppColors.textPlaceholder,
                        )
                      : AppTextStyles.input,
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}
