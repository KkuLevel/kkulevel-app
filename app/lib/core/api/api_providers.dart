import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../config/app_config.dart';
import '../router/app_router.dart';
import 'api_client.dart';
import 'auth_image_cache.dart';
import 'token_storage.dart';

export 'api_client.dart';
export 'api_exception.dart';
export 'auth_image_cache.dart';
export 'token_storage.dart';

/// 토큰 저장소. 로그인 성공 시 `ref.read(tokenStorageProvider).writeToken(token)`.
final tokenStorageProvider = Provider<TokenStorage>(
  (ref) => SecureTokenStorage(),
);

final dioProvider = Provider<Dio>((ref) {
  return createDio(
    baseUrl: AppConfig.apiBaseUrl,
    tokenStorage: ref.watch(tokenStorageProvider),
    onUnauthorized: () {
      // 토큰이 만료돼 로그인 화면으로 가요. 다음 사용자에게 이전 사용자의 사진이 보이지 않게 캐시도 지워요
      unawaited(ref.read(authImageCacheProvider).clear());
      ref.read(routerProvider).goNamed(AppRoute.login.name);
    },
  );
});

/// repository에서 `ref.watch(apiClientProvider)`로 받아 써요.
final apiClientProvider = Provider<ApiClient>(
  (ref) => ApiClient(ref.watch(dioProvider)),
);
