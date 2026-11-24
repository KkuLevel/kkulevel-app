import 'dart:async';

import 'package:flutter_cache_manager/flutter_cache_manager.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/config/app_config.dart';
import 'package:kkulevel/shared/widgets/app_auth_image.dart';
import 'package:material_ui/material_ui.dart';

/// 실제로 내려받지 않고, 어떤 URL·헤더로 요청했는지만 기록해요. 응답은 항상 실패예요.
class _FakeCacheManager extends Fake implements BaseCacheManager {
  final requests = <({String url, Map<String, String>? headers})>[];
  int emptyCacheCalls = 0;

  @override
  Stream<FileResponse> getFileStream(
    String url, {
    String? key,
    Map<String, String>? headers,
    bool withProgress = false,
  }) {
    requests.add((url: url, headers: headers));
    return Stream.error(HttpExceptionWithStatus(404, 'not found'));
  }

  @override
  Future<void> emptyCache() async => emptyCacheCalls++;
}

void main() {
  group('resolveImageUrl', () {
    test('서버가 준 경로를 base URL 뒤에 붙인다', () {
      expect(
        resolveImageUrl('/photos/7/thumb?v=1', baseUrl: 'http://10.0.2.2:8080'),
        'http://10.0.2.2:8080/photos/7/thumb?v=1',
      );
      expect(
        resolveImageUrl('photos/7/thumb', baseUrl: 'https://api.example.com/'),
        'https://api.example.com/photos/7/thumb',
      );
    });

    test('전체 URL이면 그대로 쓴다', () {
      expect(
        resolveImageUrl('https://cdn.example.com/a.jpg', baseUrl: 'http://x'),
        'https://cdn.example.com/a.jpg',
      );
    });
  });

  group('AppAuthImage', () {
    late _FakeCacheManager cache;
    late InMemoryTokenStorage tokens;
    late ProviderContainer container;

    setUp(() {
      cache = _FakeCacheManager();
      tokens = InMemoryTokenStorage('token-a');
      container = ProviderContainer(
        overrides: [
          tokenStorageProvider.overrideWithValue(tokens),
          authImageCacheManagerProvider.overrideWithValue(cache),
        ],
      );
      addTearDown(container.dispose);
    });

    Future<void> pumpImage(WidgetTester tester, String url) async {
      await tester.pumpWidget(
        UncontrolledProviderScope(
          container: container,
          child: MaterialApp(
            home: Scaffold(body: AppAuthImage(url: url, width: 96, height: 96)),
          ),
        ),
      );
      // 토큰 읽기 → 요청 → 실패 표시까지 기다려요
      await tester.pumpAndSettle();
    }

    testWidgets('base URL을 붙이고 저장된 토큰을 Authorization 헤더로 보낸다', (tester) async {
      await pumpImage(tester, '/photos/7/thumb?v=1');

      expect(cache.requests, isNotEmpty);
      expect(
        cache.requests.last.url,
        '${AppConfig.apiBaseUrl}/photos/7/thumb?v=1',
      );
      expect(cache.requests.last.headers, {'Authorization': 'Bearer token-a'});
    });

    testWidgets('불러오지 못하면 실패 아이콘을 보여 준다', (tester) async {
      await pumpImage(tester, '/photos/404/thumb');

      expect(find.byIcon(Icons.broken_image_outlined), findsOneWidget);
    });

    testWidgets('토큰이 없으면 Authorization 헤더를 넣지 않는다', (tester) async {
      await tokens.deleteToken();

      await pumpImage(tester, '/photos/7/thumb');

      expect(cache.requests.last.headers, isEmpty);
    });

    testWidgets('캐시를 지우면 디스크 캐시를 비우고 다음 요청은 새 토큰을 쓴다', (tester) async {
      await pumpImage(tester, '/photos/7/thumb?v=1');

      // 같은 기기에서 다른 계정으로 로그인한 상황
      await tokens.writeToken('token-b');
      await tester.runAsync(
        () => container.read(authImageCacheProvider).clear(),
      );
      await pumpImage(tester, '/photos/8/thumb?v=1');

      expect(cache.emptyCacheCalls, 1);
      expect(cache.requests.last.headers, {'Authorization': 'Bearer token-b'});
    });
  });
}
