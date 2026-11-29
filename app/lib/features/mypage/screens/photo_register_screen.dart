import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../../../shared/photo/level_photo.dart';
import '../providers/my_photos_provider.dart';
import '../widgets/photo_thumb.dart';

/// 08-D 사진 등록 (레벨 확인)
///
/// 08-C에서 고른 사진([filePath])의 레벨을 확인하고 저장해요.
/// 고른 레벨에 3장이 다 차 있으면 바꿀 사진을 골라야 저장할 수 있어요.
///
/// 저장한 뒤에는 08-A로 가요. [popOnSave]면(06 등에서 연 경우) 저장한 레벨을 결과로 pop해서
/// 08-C를 연 화면으로 돌아가요.
class PhotoRegisterScreen extends ConsumerStatefulWidget {
  const PhotoRegisterScreen({
    super.key,
    this.filePath,
    this.initialLevel = 3,
    this.popOnSave = false,
  });

  final String? filePath;
  final int initialLevel;
  final bool popOnSave;

  @override
  ConsumerState<PhotoRegisterScreen> createState() =>
      _PhotoRegisterScreenState();
}

class _PhotoRegisterScreenState extends ConsumerState<PhotoRegisterScreen> {
  late int _level = widget.initialLevel.clamp(1, 5);
  int? _replaceId;
  bool _saving = false;

  Future<void> _save(String path, bool full) async {
    setState(() => _saving = true);
    final notifier = ref.read(myPhotosProvider.notifier);
    try {
      final replaceId = _replaceId;
      if (full && replaceId != null) {
        await notifier.replaceFile(replaceId, path);
      } else {
        await notifier.upload(level: _level, filePath: path);
      }
      if (!mounted) return;
      if (widget.popOnSave) {
        context.pop(_level);
      } else {
        context.goRoute(AppRoute.mypage);
      }
    } on Object catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
          ..hideCurrentSnackBar()
          ..showSnackBar(SnackBar(content: Text(photoErrorText(e))));
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final path = widget.filePath;
    if (path == null) {
      return Scaffold(
        appBar: AppBar(title: const Text('사진 등록')),
        body: const Center(child: Text('사진을 다시 골라 주세요')),
      );
    }
    final inLevel = (ref.watch(myPhotosProvider).value ?? const <LevelPhoto>[])
        .ofLevel(_level);
    final full = inLevel.length >= LevelPhoto.slotsPerLevel;
    final canSave = !_saving && (!full || _replaceId != null);

    return PopScope(
      canPop: !_saving,
      child: Scaffold(
        appBar: AppBar(title: const Text('사진 등록')),
        body: ListView(
          padding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.screenHorizontal,
            vertical: AppSpacing.xl,
          ),
          children: [
            ClipRRect(
              borderRadius: BorderRadius.circular(AppRadius.image),
              child: AspectRatio(
                aspectRatio: 3 / 4,
                child: Image.file(
                  File(path),
                  fit: BoxFit.cover,
                  errorBuilder: (_, _, _) =>
                      const ColoredBox(color: AppColors.surfaceMuted),
                ),
              ),
            ),
            const SizedBox(height: AppSpacing.xxxl),
            const Text('이 사진은 내 기준 몇 레벨?', style: AppTextStyles.title),
            const SizedBox(height: AppSpacing.l),
            LevelSlider(
              value: _level,
              onChanged: _saving
                  ? null
                  : (v) => setState(() {
                      _level = v;
                      _replaceId = null;
                    }),
              startLabel: '집 앞 편의점',
              endLabel: '꾸꾸꾸꾸꾸',
            ),
            if (full) ...[
              const SizedBox(height: AppSpacing.xxxl),
              Text(
                '레벨 $_level에는 이미 3장이 있어요. 바꿀 사진을 골라 주세요.',
                style: AppTextStyles.body,
              ),
              const SizedBox(height: AppSpacing.l),
              Row(
                children: [
                  for (final p in inLevel) ...[
                    if (p != inLevel.first) const SizedBox(width: AppSpacing.m),
                    _ReplaceChoice(
                      photo: p,
                      selected: p.id == _replaceId,
                      onTap: _saving
                          ? null
                          : () => setState(() => _replaceId = p.id),
                    ),
                  ],
                ],
              ),
            ],
            const SizedBox(height: AppSpacing.xxxl),
            AppPrimaryButton(
              label: full ? '바꿔서 저장' : '저장',
              isLoading: _saving,
              onPressed: canSave ? () => _save(path, full) : null,
            ),
          ],
        ),
      ),
    );
  }
}

class _ReplaceChoice extends StatelessWidget {
  const _ReplaceChoice({
    required this.photo,
    required this.selected,
    required this.onTap,
  });

  final LevelPhoto photo;
  final bool selected;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      selected: selected,
      button: true,
      label: '${photo.slot}번째 사진 바꾸기',
      child: GestureDetector(
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.all(AppSpacing.xxs),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(AppRadius.input + 2),
            border: Border.all(
              color: selected ? AppColors.primary : Colors.transparent,
              width: 2,
            ),
          ),
          child: PhotoThumb(url: photo.thumbUrl, size: 88),
        ),
      ),
    );
  }
}
