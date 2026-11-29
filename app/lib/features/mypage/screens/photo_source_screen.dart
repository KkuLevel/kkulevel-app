import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../data/photo_picker.dart';
import '../providers/my_photos_provider.dart';
import '../widgets/photo_thumb.dart';

/// 08-C 사진 추가 (출처 선택)
///
/// 카메라 / 앨범에서 고르면
/// - 새 사진이면 08-D(레벨 확인)로 가요.
/// - 교체([replaceId])면 바로 바꾸고 08-B로 돌아가요.
///
/// 사진 권한은 OS가 처음 한 번 물어봐요. Android 13 이상 앨범은 권한 없이 사진 선택기를 써요.
class PhotoSourceScreen extends ConsumerStatefulWidget {
  const PhotoSourceScreen({
    super.key,
    this.level,
    this.replaceId,
    this.popOnSave = false,
  });

  final int? level;
  final int? replaceId;

  /// 06처럼 다른 화면에서 열었으면 08-D 저장 뒤 08-A 대신 그 화면으로 돌아가요.
  final bool popOnSave;

  @override
  ConsumerState<PhotoSourceScreen> createState() => _PhotoSourceScreenState();
}

class _PhotoSourceScreenState extends ConsumerState<PhotoSourceScreen> {
  bool _busy = false;

  Future<void> _pick(PhotoSource source) async {
    setState(() => _busy = true);
    try {
      final path = await ref.read(photoPickerProvider).pick(source);
      if (path == null || !mounted) return; // 취소
      final replaceId = widget.replaceId;
      if (replaceId != null) {
        await ref.read(myPhotosProvider.notifier).replaceFile(replaceId, path);
        if (mounted) context.pop();
        return;
      }
      final query = {'path': path, 'level': '${widget.level ?? 3}'};
      if (widget.popOnSave) {
        // pushReplacement는 이 화면을 연 쪽의 `await`를 끝내지 않아요 (go_router가 이 화면의
        // completer를 버리고 08-D에 새로 만들어요). 그래서 08-D를 위에 쌓고, 08-D가 돌려준
        // 결과(저장한 레벨, 뒤로 가기면 null)를 그대로 넘기며 이 화면도 닫아요.
        // 08-D에서 뒤로 가도 이 화면을 건너뛰고 연 화면으로 돌아가요.
        final saved = await context.pushNamed<int>(
          AppRoute.photoRegister.name,
          queryParameters: {...query, 'pop_on_save': '1'},
        );
        if (mounted) context.pop(saved);
        return;
      }
      // 뒤로 가기를 누르면 08-D에서 08-A로 바로 돌아가게 이 화면을 바꿔 끼워요
      context.pushReplacementNamed(
        AppRoute.photoRegister.name,
        queryParameters: query,
      );
    } on Object catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
          ..hideCurrentSnackBar()
          ..showSnackBar(SnackBar(content: Text(_errorText(e))));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  /// 카메라 권한을 거절했거나 카메라가 없으면 image_picker가 PlatformException을 던져요
  static String _errorText(Object e) => e is PlatformException
      ? '사진을 가져오지 못했어요. 설정에서 카메라·사진 권한을 확인해 주세요'
      : photoErrorText(e);

  @override
  Widget build(BuildContext context) {
    final replacing = widget.replaceId != null;
    return Scaffold(
      appBar: AppBar(title: Text(replacing ? '사진 바꾸기' : '사진 추가')),
      body: Padding(
        padding: const EdgeInsets.all(AppSpacing.screenHorizontal),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (widget.level != null) ...[
              Text('레벨 ${widget.level}', style: AppTextStyles.caption),
              const SizedBox(height: AppSpacing.m),
            ],
            const Text('어디서 사진을 가져올까요?', style: AppTextStyles.title),
            const SizedBox(height: AppSpacing.xxxl),
            _SourceTile(
              icon: Icons.photo_camera_outlined,
              label: '카메라로 찍기',
              onTap: _busy ? null : () => _pick(PhotoSource.camera),
            ),
            const SizedBox(height: AppSpacing.l),
            _SourceTile(
              icon: Icons.photo_library_outlined,
              label: '앨범에서 고르기',
              onTap: _busy ? null : () => _pick(PhotoSource.gallery),
            ),
            if (_busy) ...[
              const SizedBox(height: AppSpacing.xxxl),
              const Center(child: CircularProgressIndicator()),
            ],
          ],
        ),
      ),
    );
  }
}

class _SourceTile extends StatelessWidget {
  const _SourceTile({required this.icon, required this.label, this.onTap});

  final IconData icon;
  final String label;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: AppColors.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(AppRadius.card),
        side: const BorderSide(color: AppColors.borderLight),
      ),
      clipBehavior: Clip.antiAlias,
      child: ListTile(
        contentPadding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.xl,
          vertical: AppSpacing.m,
        ),
        leading: Icon(icon, color: AppColors.textPrimary),
        title: Text(label, style: AppTextStyles.subtitle),
        trailing: const Icon(Icons.chevron_right),
        enabled: onTap != null,
        onTap: onTap,
      ),
    );
  }
}
