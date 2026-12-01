import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/push/push_service.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/appointment/data/invite_sharer.dart';
import 'package:kkulevel/features/appointment/data/level_outfit_repository.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';
import 'package:kkulevel/features/mypage/data/photo_picker.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:kkulevel/shared/feedback/feedback_repository.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/push/fake_push_messaging.dart';

/// 03~10 화면 테스트용 앱. 샘플 약속(가짜 저장소)과 라우터를 돌려줘요.
///
/// 알림 권한은 이미 허용한 상태라 04-C 없이 바로 다음 화면으로 가요.
/// [askNotification]을 켜면 첫 약속처럼 04-C를 거쳐요.
/// 레벨 사진은 기본으로 하나도 없어요. 있게 하려면 [photos]을 넘겨요.
/// 사진 대신 보여 줄 기준 착장(P-4)도 기본으로 없어요. 있게 하려면 [levelOutfits]를 넘겨요.
/// 공유는 OS 공유 시트 대신 [inviteSharer](기본은 기록만 하는 가짜)로 가요.
/// 피드백 대기 목록(03 배너)은 기본으로 비어 있어요. 있게 하려면 [feedback]을 넘겨요.
Future<({GoRouter router, FakeAppointmentRepository repo})> pumpAppointmentApp(
  WidgetTester tester,
  String location, {
  FakeAppointmentRepository? repo,
  bool askNotification = false,
  PhotoRepository? photos,
  LevelOutfitRepository? levelOutfits,
  PhotoPicker? photoPicker,
  InviteSharer? inviteSharer,
  FeedbackRepository? feedback,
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
        photoRepositoryProvider.overrideWithValue(
          photos ?? FakePhotoRepository(),
        ),
        levelOutfitRepositoryProvider.overrideWithValue(
          levelOutfits ?? FakeLevelOutfitRepository(),
        ),
        if (photoPicker != null)
          photoPickerProvider.overrideWithValue(photoPicker),
        inviteSharerProvider.overrideWithValue(
          inviteSharer ?? FakeInviteSharer(),
        ),
        feedbackRepositoryProvider.overrideWithValue(
          feedback ?? FakeFeedbackRepository(),
        ),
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

/// 공유 시트를 열지 않고 보낸 문구만 기록해요.
/// [error]를 주면 공유 시트를 열지 못한 것처럼 던지고, [pending]을 주면 끝날 때까지 공유 중으로 남아요.
class FakeInviteSharer implements InviteSharer {
  FakeInviteSharer({this.error, this.pending});

  final Exception? error;
  final Completer<void>? pending;
  final texts = <String>[];
  final origins = <Rect?>[];

  @override
  Future<void> share(String text, {Rect? origin}) async {
    texts.add(text);
    origins.add(origin);
    if (error case final error?) throw error;
    await pending?.future;
  }
}
