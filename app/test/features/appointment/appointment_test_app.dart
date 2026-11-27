import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/push/push_service.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/appointment/data/level_photo_lookup.dart';
import 'package:kkulevel/features/mypage/data/photo_picker.dart';
import 'package:kkulevel/features/mypage/data/photo_repository.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/push/fake_push_messaging.dart';

/// 03~10 화면 테스트용 앱. 샘플 약속(가짜 저장소)과 라우터를 돌려줘요.
///
/// 알림 권한은 이미 허용한 상태라 04-C 없이 바로 다음 화면으로 가요.
/// [askNotification]을 켜면 첫 약속처럼 04-C를 거쳐요.
/// 레벨 사진은 기본으로 하나도 없어요. 있게 하려면 [photoLookup]을 넘겨요.
/// 06 → 08-C·08-D 흐름을 보려면 [photoRepository]와 [photoPicker]를 넘겨요.
Future<({GoRouter router, FakeAppointmentRepository repo})> pumpAppointmentApp(
  WidgetTester tester,
  String location, {
  FakeAppointmentRepository? repo,
  bool askNotification = false,
  LevelPhotoLookup photoLookup = const NoLevelPhotoLookup(),
  FakePhotoRepository? photoRepository,
  PhotoPicker? photoPicker,
}) async {
  SharedPreferences.setMockInitialValues({});
  // Figma 프레임과 같은 393×852 화면. 기본 800×600이면 긴 목록의 아래쪽을 그리지 않아요
  tester.view
    ..physicalSize = const Size(393 * 3, 852 * 3)
    ..devicePixelRatio = 3;
  addTearDown(tester.view.reset);
  final router = createRouter(initialLocation: location);
  final fake = repo ?? FakeAppointmentRepository.sample();
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        routerProvider.overrideWithValue(router),
        appointmentRepositoryProvider.overrideWithValue(fake),
        levelPhotoLookupProvider.overrideWithValue(photoLookup),
        photoRepositoryProvider.overrideWithValue(
          photoRepository ?? FakePhotoRepository(),
        ),
        if (photoPicker != null)
          photoPickerProvider.overrideWithValue(photoPicker),
        pushMessagingProvider.overrideWithValue(
          FakePushMessaging(
            current: askNotification
                ? PushPermission.notDetermined
                : PushPermission.granted,
          ),
        ),
        // 로그인 전이라 기기 토큰 등록 요청은 보내지 않아요
        tokenStorageProvider.overrideWithValue(InMemoryTokenStorage()),
      ],
      child: const KkuLevelApp(),
    ),
  );
  await tester.pumpAndSettle();
  return (router: router, repo: fake);
}
