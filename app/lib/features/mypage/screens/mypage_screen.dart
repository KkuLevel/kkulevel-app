import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../../../shared/auth/session_provider.dart';
import '../../../shared/photo/level_photo.dart';
import '../providers/my_photos_provider.dart';
import '../widgets/level_photo_row.dart';
import '../widgets/photo_thumb.dart';

/// 08-A 마이페이지
///
/// 프로필, 레벨 1~5별 내 사진(레벨당 3칸, 썸네일만), 기준 레벨 다시 매기기.
/// 친구 코드 영역은 확장 범위라 넣지 않았어요.
class MypageScreen extends ConsumerStatefulWidget {
  const MypageScreen({super.key});

  @override
  ConsumerState<MypageScreen> createState() => _MypageScreenState();
}

class _MypageScreenState extends ConsumerState<MypageScreen> {
  bool _loggingOut = false;

  @override
  Widget build(BuildContext context) {
    final photos = ref.watch(myPhotosProvider);
    return Scaffold(
      appBar: AppBar(title: const Text('마이')),
      body: RefreshIndicator(
        onRefresh: () => ref.read(myPhotosProvider.notifier).refresh(),
        child: ListView(
          padding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.screenHorizontal,
            vertical: AppSpacing.xl,
          ),
          children: [
            const _Profile(),
            const SizedBox(height: AppSpacing.xxxl),
            const Text('레벨별 내 사진', style: AppTextStyles.title),
            const SizedBox(height: AppSpacing.xs),
            const Text(
              '레벨마다 3장까지 올릴 수 있어요. 약속 레벨을 고를 때 참고로 보여 줘요.',
              style: AppTextStyles.helper,
            ),
            const SizedBox(height: AppSpacing.xl),
            switch (photos) {
              AsyncData(:final value) => _LevelRows(photos: value),
              AsyncError(:final error) => _LoadError(
                text: photoErrorText(error),
                onRetry: () => ref.invalidate(myPhotosProvider),
              ),
              _ => const Padding(
                padding: EdgeInsets.all(AppSpacing.xxxl),
                child: Center(child: CircularProgressIndicator()),
              ),
            },
            const SizedBox(height: AppSpacing.xxxl),
            AppSecondaryButton(
              label: '기준 레벨 다시 매기기',
              // #28의 재평가 진입 계약. 완료 후 02-9 대신 이 화면으로 돌아와요.
              onPressed: () => context.pushNamed(
                AppRoute.onboardingRate.name,
                queryParameters: {'from': 'mypage'},
              ),
            ),
            const SizedBox(height: AppSpacing.m),
            TextButton(
              onPressed: _loggingOut ? null : () => unawaited(_logout()),
              child: const Text('로그아웃'),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _logout() async {
    setState(() => _loggingOut = true);
    try {
      await ref.read(sessionProvider.notifier).logout();
      if (mounted) context.goRoute(AppRoute.login);
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('로그아웃하지 못했어요. 다시 시도해 주세요')),
        );
      }
    } finally {
      if (mounted) setState(() => _loggingOut = false);
    }
  }
}

class _Profile extends ConsumerWidget {
  const _Profile();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final nickname = ref.watch(sessionProvider)?.user.nickname;
    return Row(
      children: [
        const CircleAvatar(
          radius: 28,
          backgroundColor: AppColors.surfaceMuted,
          child: Icon(Icons.person, color: AppColors.iconPlaceholder),
        ),
        const SizedBox(width: AppSpacing.l),
        Expanded(
          child: Text(
            nickname?.trim().isNotEmpty == true ? nickname! : '내 프로필',
            style: AppTextStyles.subtitle,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
          ),
        ),
      ],
    );
  }
}

class _LevelRows extends StatelessWidget {
  const _LevelRows({required this.photos});

  final List<LevelPhoto> photos;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        for (final level in LevelPhoto.levels) ...[
          if (level > 1) const SizedBox(height: AppSpacing.xl),
          LevelPhotoRow(
            level: level,
            photos: photos,
            onTapPhoto: (p) => context.pushNamed(
              AppRoute.photoManage.name,
              queryParameters: {'id': '${p.id}'},
            ),
            onTapEmpty: () => context.pushNamed(
              AppRoute.photoSource.name,
              queryParameters: {'level': '$level'},
            ),
          ),
        ],
      ],
    );
  }
}

class _LoadError extends StatelessWidget {
  const _LoadError({required this.text, required this.onRetry});

  final String text;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Text(text, style: AppTextStyles.body),
        TextButton(onPressed: onRetry, child: const Text('다시 불러오기')),
      ],
    );
  }
}
