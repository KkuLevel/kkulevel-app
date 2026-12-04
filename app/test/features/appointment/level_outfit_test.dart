import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_client.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/core/api/token_storage.dart';
import 'package:kkulevel/features/appointment/data/level_outfit_repository.dart';
import 'package:kkulevel/features/appointment/providers/level_outfit_provider.dart';
import 'package:kkulevel/shared/photo/level_photo.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';
import 'package:kkulevel/shared/widgets/app_auth_image.dart';
import 'package:kkulevel/shared/widgets/level_slider.dart';

import 'appointment_test_app.dart';

/// 요청 경로를 기록하고 정해진 JSON을 돌려주는 어댑터.
class _JsonAdapter implements HttpClientAdapter {
  _JsonAdapter(this.body);

  final Object body;
  final paths = <String>[];

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    paths.add(options.path);
    return ResponseBody.fromString(
      jsonEncode(body),
      200,
      headers: {
        Headers.contentTypeHeader: [Headers.jsonContentType],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

/// 늘 실패하는 저장소 (서버가 아직 이 API를 모르거나 네트워크가 끊긴 때)
class _FailingLevelOutfitRepository implements LevelOutfitRepository {
  @override
  Future<Map<int, String>> fetchAll() async => throw const ApiException(
    statusCode: 404,
    code: 'NOT_FOUND',
    message: 'not found',
  );
}

Finder _image(String url) =>
    find.byWidgetPredicate((w) => w is AppAuthImage && w.url == url);

const _outfits = {
  1: 'file:///nowhere/outfit-1.jpg',
  2: 'file:///nowhere/outfit-2.jpg',
  3: 'file:///nowhere/outfit-3.jpg',
  4: 'file:///nowhere/outfit-4.jpg',
  5: 'file:///nowhere/outfit-5.jpg',
};

void main() {
  group('GET /onboarding/level-outfits', () {
    test('items를 레벨 → 이미지 경로로 바꾼다', () async {
      final dio = createDio(
        baseUrl: 'http://test.local',
        tokenStorage: InMemoryTokenStorage(),
        onUnauthorized: () {},
      );
      final adapter = _JsonAdapter({
        'items': [
          {'level': 1, 'image_url': '/onboarding/outfits/8/image'},
          {'level': 2, 'image_url': '/onboarding/outfits/8/image'},
          {'level': 3, 'image_url': '/onboarding/outfits/11/image'},
        ],
      });
      dio.httpClientAdapter = adapter;

      final urls = await ApiLevelOutfitRepository(ApiClient(dio)).fetchAll();

      expect(adapter.paths, ['/onboarding/level-outfits']);
      expect(urls, {
        1: '/onboarding/outfits/8/image',
        2: '/onboarding/outfits/8/image',
        3: '/onboarding/outfits/11/image',
      });
    });

    test('받지 못하면 빈 Map이라 빈 카드를 그대로 보여 준다', () async {
      final container = ProviderContainer(
        overrides: [
          levelOutfitRepositoryProvider.overrideWithValue(
            _FailingLevelOutfitRepository(),
          ),
        ],
      );
      addTearDown(container.dispose);
      final subscription = container.listen(levelOutfitUrlsProvider, (_, _) {});
      addTearDown(subscription.close);

      expect(await container.read(levelOutfitUrlsProvider.future), isEmpty);
    });
  });

  group('05 레벨 입력', () {
    testWidgets('고른 레벨에 내 사진이 없으면 내가 그 점수를 준 기준 착장을 보여 준다', (tester) async {
      final outfits = FakeLevelOutfitRepository(_outfits);
      // 동아리 회식: 내가 고른 레벨 3
      await pumpAppointmentApp(
        tester,
        '/home/appointments/2/level',
        levelOutfits: outfits,
      );

      expect(_image(_outfits[3]!), findsOneWidget);
      expect(find.text('기준 착장'), findsOneWidget);
      expect(find.text('내 기준 Lv 3 착장'), findsNothing);

      // 슬라이더 오른쪽 끝(5)으로 바꿔도 다시 부르지 않고 받아 둔 것에서 골라요
      final slider = tester.getRect(find.byType(LevelSlider));
      await tester.tapAt(Offset(slider.right - 4, slider.top + 20));
      await tester.pumpAndSettle();

      expect(_image(_outfits[5]!), findsOneWidget);
      expect(_image(_outfits[3]!), findsNothing);
      expect(outfits.calls, 1);
    });

    testWidgets('그 레벨에 내 사진이 있으면 내 사진만 보여 준다', (tester) async {
      await pumpAppointmentApp(
        tester,
        '/home/appointments/2/level',
        photos: FakePhotoRepository([
          const LevelPhoto(
            id: 1,
            level: 3,
            slot: 1,
            imageUrl: 'file:///nowhere/mine-3.jpg',
            thumbUrl: 'file:///nowhere/mine-3.jpg',
          ),
        ]),
        levelOutfits: FakeLevelOutfitRepository(_outfits),
      );

      expect(_image('file:///nowhere/mine-3.jpg'), findsOneWidget);
      expect(_image(_outfits[3]!), findsNothing);
      expect(find.text('기준 착장'), findsNothing);
    });

    testWidgets('기준 착장도 없으면 지금처럼 빈 카드에 안내를 보여 준다', (tester) async {
      await pumpAppointmentApp(
        tester,
        '/home/appointments/2/level',
        levelOutfits: _FailingLevelOutfitRepository(),
      );

      expect(find.text('내 기준 Lv 3 착장'), findsOneWidget);
      expect(find.text('레벨 사진을 등록하면 여기에 보여요'), findsOneWidget);
      expect(find.text('기준 착장'), findsNothing);
    });
  });

  testWidgets('06 결과도 내 사진이 없으면 결과 레벨의 기준 착장을 보여 주고 사진 등록은 그대로 권한다', (
    tester,
  ) async {
    // 을지로 저녁: 내 결과 레벨 4
    await pumpAppointmentApp(
      tester,
      '/home/appointments/3/result',
      levelOutfits: FakeLevelOutfitRepository(_outfits),
    );

    expect(_image(_outfits[4]!), findsOneWidget);
    expect(find.text('기준 착장'), findsOneWidget);
    expect(find.text('내 Lv 4 사진이 아직 없어요'), findsNothing);
    expect(find.text('내 사진 등록하기'), findsOneWidget);
  });
}
