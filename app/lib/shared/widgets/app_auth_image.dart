import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_providers.dart';
import '../../core/theme/app_theme.dart';

/// 인증이 필요한 서버 사진을 보여 줘요 (레벨 사진의 `image_url`, `thumb_url`).
///
/// - [url]은 서버가 준 경로 그대로 넣어요 (`/photos/7/thumb?v=...`). base URL은 알아서 붙여요.
/// - 저장된 토큰을 `Authorization: Bearer <token>`으로 붙여서 받아요.
/// - URL을 캐시 키로 써요. 사진을 교체하면 서버가 `v`를 바꿔 주니까 바로 새 사진이 보여요.
/// - 로그아웃할 때는 `ref.read(authImageCacheProvider).clear()`를 불러 캐시를 지워요.
///
/// ```dart
/// AppAuthImage(url: photo.thumbUrl, width: 96, height: 96, borderRadius: AppRadius.card)
/// ```
class AppAuthImage extends ConsumerWidget {
  const AppAuthImage({
    super.key,
    required this.url,
    this.width,
    this.height,
    this.fit = BoxFit.cover,
    this.borderRadius = 0,
  });

  final String url;
  final double? width;
  final double? height;
  final BoxFit fit;
  final double borderRadius;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final headers = ref.watch(authImageHeadersProvider);
    final child = switch (headers) {
      // 캐시를 지운 뒤 토큰을 다시 읽는 동안에는 이전 값(이전 사용자의 토큰)이 남아 있어서 기다려요
      AsyncValue(isLoading: true) => const _ImageBox(),
      AsyncData(:final value) => CachedNetworkImage(
        imageUrl: resolveImageUrl(url),
        httpHeaders: value,
        cacheManager: ref.watch(authImageCacheManagerProvider),
        width: width,
        height: height,
        fit: fit,
        // 썸네일을 원본 크기로 디코딩하지 않게 화면 크기에 맞춰요 (08-A에 15장)
        memCacheWidth: _decodeWidth(context),
        fadeInDuration: const Duration(milliseconds: 150),
        placeholder: (_, _) => const _ImageBox(),
        errorWidget: (_, _, _) => const _ImageBox(failed: true),
      ),
      AsyncError() => const _ImageBox(failed: true),
      _ => const _ImageBox(),
    };
    return ClipRRect(
      borderRadius: BorderRadius.circular(borderRadius),
      child: SizedBox(width: width, height: height, child: child),
    );
  }

  int? _decodeWidth(BuildContext context) {
    final w = width;
    if (w == null || !w.isFinite) return null;
    return (w * MediaQuery.devicePixelRatioOf(context)).round();
  }
}

/// 불러오는 중이면 회색 칸, 실패하면(401·403·404, 네트워크) 회색 칸 + 아이콘
class _ImageBox extends StatelessWidget {
  const _ImageBox({this.failed = false});

  final bool failed;

  @override
  Widget build(BuildContext context) {
    return ColoredBox(
      color: AppColors.surfaceMuted,
      child: failed
          ? const Center(
              child: Icon(
                Icons.broken_image_outlined,
                color: AppColors.iconPlaceholder,
                semanticLabel: '사진을 불러오지 못했어요',
              ),
            )
          // 크기는 부모(AppAuthImage의 width·height)를 따라요
          : const SizedBox.shrink(),
    );
  }
}
