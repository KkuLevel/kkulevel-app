import 'package:flutter_cache_manager/flutter_cache_manager.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../config/app_config.dart';
import 'api_providers.dart';

/// 서버 사진 파일(`/photos/{id}/image`, `/thumb`)의 디스크 캐시. 테스트에서 가짜로 바꿔 끼워요.
final authImageCacheManagerProvider = Provider<BaseCacheManager>(
  (ref) => DefaultCacheManager(),
);

/// 사진 요청에 붙일 인증 헤더. 토큰이 없으면 빈 맵이에요.
///
/// 한 번 읽은 값을 계속 써요. 사용자가 바뀌면 [AuthImageCache.clear]가 다시 읽게 해요.
final authImageHeadersProvider = FutureProvider<Map<String, String>>((
  ref,
) async {
  final token = await ref.watch(tokenStorageProvider).readToken();
  if (token == null || token.isEmpty) return const {};
  return {'Authorization': 'Bearer $token'};
});

/// `ref.read(authImageCacheProvider).clear()`
final authImageCacheProvider = Provider<AuthImageCache>(AuthImageCache.new);

/// 사진 캐시를 지워요. **로그아웃할 때 꼭 불러요.**
///
/// 캐시 키는 URL뿐이고 토큰은 들어가지 않아요. 지우지 않으면 같은 기기에서 다른 계정으로 로그인했을 때
/// 이전 사용자의 사진이 캐시에서 보일 수 있어요. 토큰이 만료돼서(401) 로그인 화면으로 갈 때는
/// `dioProvider`가 이미 불러요.
class AuthImageCache {
  AuthImageCache(this._ref);

  final Ref _ref;

  Future<void> clear() async {
    // 다음 사진 요청이 새 토큰을 읽게 해요
    _ref.invalidate(authImageHeadersProvider);
    // 메모리 캐시(디코딩된 이미지)와 디스크 캐시를 둘 다 지워요
    PaintingBinding.instance.imageCache
      ..clear()
      ..clearLiveImages();
    await _ref.read(authImageCacheManagerProvider).emptyCache();
  }
}

/// 서버가 준 사진 경로(`/photos/7/thumb?v=...`)를 base URL과 합쳐요. 전체 URL이면 그대로 써요.
String resolveImageUrl(String path, {String baseUrl = AppConfig.apiBaseUrl}) {
  if (path.startsWith('http://') || path.startsWith('https://')) return path;
  final base = baseUrl.endsWith('/')
      ? baseUrl.substring(0, baseUrl.length - 1)
      : baseUrl;
  return path.startsWith('/') ? '$base$path' : '$base/$path';
}
