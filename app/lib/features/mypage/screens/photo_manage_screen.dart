import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../../../shared/photo/level_photo.dart';
import '../providers/my_photos_provider.dart';
import '../widgets/photo_thumb.dart';

/// 08-B 레벨 사진 관리
///
/// 08-A에서 누른 사진([photoId])을 크게 보여 주고 교체·레벨 변경·삭제를 해요.
/// 디자인은 바텀시트지만, 사진을 크게 보여 주려고 화면으로 띄워요.
class PhotoManageScreen extends ConsumerStatefulWidget {
  const PhotoManageScreen({super.key, this.photoId});

  final int? photoId;

  @override
  ConsumerState<PhotoManageScreen> createState() => _PhotoManageScreenState();
}

class _PhotoManageScreenState extends ConsumerState<PhotoManageScreen> {
  bool _busy = false;

  @override
  Widget build(BuildContext context) {
    final photos = ref.watch(myPhotosProvider).value;
    final id = widget.photoId;
    final photo = id == null ? null : photos?.byId(id);
    return Scaffold(
      appBar: AppBar(
        title: Text(photo == null ? '사진' : '레벨 ${photo.level} 사진'),
      ),
      body: photo == null
          ? Center(
              child: photos == null
                  ? const CircularProgressIndicator()
                  : const Text('사진을 찾을 수 없어요', style: AppTextStyles.body),
            )
          : Padding(
              padding: const EdgeInsets.fromLTRB(
                AppSpacing.screenHorizontal,
                AppSpacing.xl,
                AppSpacing.screenHorizontal,
                AppSpacing.screenBottom,
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Expanded(
                    child: PhotoThumb(url: photo.imageUrl, fit: BoxFit.contain),
                  ),
                  const SizedBox(height: AppSpacing.xl),
                  Text(
                    '레벨 ${photo.level} · ${photo.slot}번째 칸',
                    style: AppTextStyles.caption,
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: AppSpacing.xl),
                  AppPrimaryButton(
                    label: '사진 바꾸기',
                    isLoading: _busy,
                    onPressed: _busy
                        ? null
                        : () => context.pushNamed(
                            AppRoute.photoSource.name,
                            queryParameters: {
                              'level': '${photo.level}',
                              'replace': '${photo.id}',
                            },
                          ),
                  ),
                  const SizedBox(height: AppSpacing.m),
                  AppSecondaryButton(
                    label: '레벨 바꾸기',
                    onPressed: _busy
                        ? null
                        : () => _changeLevel(photo, photos!),
                  ),
                  const SizedBox(height: AppSpacing.m),
                  TextButton(
                    onPressed: _busy ? null : () => _delete(photo),
                    style: TextButton.styleFrom(
                      foregroundColor: AppColors.error,
                    ),
                    child: const Text('삭제'),
                  ),
                ],
              ),
            ),
    );
  }

  Future<void> _changeLevel(LevelPhoto photo, List<LevelPhoto> photos) async {
    final level = await showModalBottomSheet<int>(
      context: context,
      builder: (context) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Padding(
              padding: EdgeInsets.all(AppSpacing.xl),
              child: Text('어느 레벨로 옮길까요?', style: AppTextStyles.subtitle),
            ),
            for (final l in LevelPhoto.levels)
              _levelTile(context, l, photo, photos.ofLevel(l).length),
          ],
        ),
      ),
    );
    if (level == null) return;
    await _run(
      () => ref.read(myPhotosProvider.notifier).move(photo.id, level: level),
      done: '레벨 $level(으)로 옮겼어요',
    );
  }

  Widget _levelTile(
    BuildContext context,
    int level,
    LevelPhoto photo,
    int count,
  ) {
    final current = level == photo.level;
    final full = count >= LevelPhoto.slotsPerLevel;
    return ListTile(
      title: Text('레벨 $level'),
      subtitle: Text(
        current
            ? '지금 레벨'
            : full
            ? '3장이 다 찼어요. 먼저 한 장을 지워 주세요'
            : '$count/${LevelPhoto.slotsPerLevel}',
      ),
      enabled: !current && !full,
      onTap: () => Navigator.of(context).pop(level),
    );
  }

  Future<void> _delete(LevelPhoto photo) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('사진을 지울까요?'),
        content: const Text('지운 사진은 되돌릴 수 없어요.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: const Text('취소'),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            style: TextButton.styleFrom(foregroundColor: AppColors.error),
            child: const Text('삭제'),
          ),
        ],
      ),
    );
    if (ok != true) return;
    final deleted = await _run(
      () => ref.read(myPhotosProvider.notifier).delete(photo.id),
    );
    if (deleted && mounted) context.pop();
  }

  /// 실패하면 SnackBar로 알려요. 성공하면 `true`.
  Future<bool> _run(Future<Object?> Function() action, {String? done}) async {
    setState(() => _busy = true);
    try {
      await action();
      if (done != null) _snack(done);
      return true;
    } on Object catch (e) {
      _snack(photoErrorText(e));
      return false;
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _snack(String text) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }
}
