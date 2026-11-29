import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/core/router/app_route.dart';
import 'package:kkulevel/features/appointment/data/level_photo_lookup.dart';
import 'package:kkulevel/features/appointment/providers/level_photo_provider.dart';
import 'package:kkulevel/features/mypage/data/level_photo.dart';
import 'package:kkulevel/features/mypage/data/photo_picker.dart';
import 'package:kkulevel/features/mypage/data/photo_repository.dart';
import 'package:kkulevel/shared/appointment/appointment.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:kkulevel/shared/widgets/level_slider.dart';
import 'package:material_ui/material_ui.dart';

import 'appointment_test_app.dart';

/// 사진 저장소(08)에 있는 그 레벨 첫 장을 돌려주고, 몇 번 불렀는지 세요.
/// 08-D에서 저장하면 다음 조회부터 그 사진이 나와요.
class _RepoPhotoLookup implements LevelPhotoLookup {
  _RepoPhotoLookup(this.repo);

  final FakePhotoRepository repo;
  final calls = <int>[];

  @override
  Future<String?> firstImageUrl(int level) async {
    calls.add(level);
    final photos = (await repo.fetchAll()).where((p) => p.level == level);
    return photos.isEmpty ? null : photos.first.imageUrl;
  }
}

class _DelayedPhotoRepository extends FakePhotoRepository {
  final saved = Completer<void>();

  @override
  Future<LevelPhoto> upload({
    required int level,
    int? slot,
    required String filePath,
  }) async {
    await saved.future;
    return super.upload(level: level, slot: slot, filePath: filePath);
  }
}

/// 고르면 항상 같은 파일을 돌려줘요.
class _FakePicker implements PhotoPicker {
  @override
  Future<String?> pick(PhotoSource source) async => '/tmp/picked.jpg';
}

LevelPhoto _photo(int id, int level, int slot) => LevelPhoto(
  id: id,
  level: level,
  slot: slot,
  imageUrl: 'file:///nowhere/$id.jpg',
  thumbUrl: 'file:///nowhere/$id.jpg',
);

void main() {
  group('06 결과', () {
    testWidgets('05-B에서 불러 둔 약속이 결과 전 상태여도, 06에 들어오면 다시 불러 결과를 보여 준다', (
      tester,
    ) async {
      // 토요일 성수 브런치를 05-B에서 보는 중 (아직 입력받는 중)
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1/waiting',
      );
      // 그사이 내가 내고 결과가 나와요 (나 3, 참여자 4 → 가짜 스케일로 4)
      await app.repo.submitLevel(1, 3);
      app.repo.setStatus(1, AppointmentStatus.resulted);

      // 결과 푸시를 탭한 것처럼 06으로 가요
      app.router.go('/home/appointments/1/result');
      await tester.pumpAndSettle();

      expect(find.text('아직 결과가 나오지 않았어요'), findsNothing);
      expect(find.text('오늘은 너 기준'), findsOneWidget);
      expect(find.text('참여자 2명 기준으로 계산했어요'), findsOneWidget);
    });

    group('[내 사진 등록하기] → 08-C·08-D', () {
      late FakePhotoRepository photos;
      late _RepoPhotoLookup lookup;

      Future<GoRouter> pumpResult(
        WidgetTester tester, {
        List<LevelPhoto> initial = const [],
        LevelPhotoLookup? photoLookup,
        FakePhotoRepository? repository,
      }) async {
        photos = repository ?? FakePhotoRepository(initial);
        lookup = _RepoPhotoLookup(photos);
        // 을지로 저녁: 내 결과 레벨 4
        final app = await pumpAppointmentApp(
          tester,
          '/home/appointments/3/result',
          photoLookup: photoLookup ?? lookup,
          photoRepository: photos,
          photoPicker: _FakePicker(),
        );
        return app.router;
      }

      Future<void> tapAndSettle(WidgetTester tester, Finder finder) async {
        await tester.ensureVisible(finder);
        await tester.tap(finder);
        await tester.pumpAndSettle();
      }

      testWidgets('08-D에서 저장하면 06으로 돌아와 그 레벨 사진을 다시 불러 보여 준다', (tester) async {
        final router = await pumpResult(tester);
        expect(lookup.calls, [4]);

        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        await tapAndSettle(tester, find.text('앨범에서 고르기'));
        expect(router.state.name, AppRoute.photoRegister.name);
        expect(router.state.uri.queryParameters['level'], '4');
        await tapAndSettle(tester, find.text('저장'));

        expect(router.state.name, AppRoute.result.name);
        expect(lookup.calls, [4, 4]);
        expect((await photos.fetchAll()).single.level, 4);
        expect(find.text('내 Lv 4 사진이 아직 없어요'), findsNothing);
        expect(find.text('내 사진 등록하기'), findsNothing);
      });

      testWidgets('저장 중 뒤로 가기와 레벨 변경을 막고 완료 후 06을 갱신한다', (tester) async {
        final delayed = _DelayedPhotoRepository();
        final router = await pumpResult(tester, repository: delayed);
        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        await tapAndSettle(tester, find.text('앨범에서 고르기'));
        await tester.ensureVisible(find.text('저장'));
        await tester.tap(find.text('저장'));
        await tester.pump();

        await tester.binding.handlePopRoute();
        await tester.pump();
        expect(router.state.name, AppRoute.photoRegister.name);
        await tester.tap(find.byType(BackButton).last);
        await tester.pump();
        expect(router.state.name, AppRoute.photoRegister.name);
        expect(
          tester.widget<LevelSlider>(find.byType(LevelSlider)).onChanged,
          isNull,
        );

        delayed.saved.complete();
        await tester.pumpAndSettle();
        expect(router.state.name, AppRoute.result.name);
        expect(lookup.calls, [4, 4]);
        expect((await photos.fetchAll()).single.level, 4);
        expect(find.text('내 사진 등록하기'), findsNothing);
      });

      testWidgets('저장 실패 후에는 뒤로 가기를 다시 허용한다', (tester) async {
        final delayed = _DelayedPhotoRepository();
        final router = await pumpResult(tester, repository: delayed);
        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        await tapAndSettle(tester, find.text('앨범에서 고르기'));
        await tester.ensureVisible(find.text('저장'));
        await tester.tap(find.text('저장'));
        await tester.pump();
        delayed.saved.completeError(Exception('upload failed'));
        await tester.pumpAndSettle();

        expect(
          tester.widget<LevelSlider>(find.byType(LevelSlider)).onChanged,
          isNotNull,
        );
        await tester.tap(find.byType(BackButton).last);
        await tester.pumpAndSettle();
        expect(router.state.name, AppRoute.result.name);
        expect(await photos.fetchAll(), isEmpty);
      });

      testWidgets('레벨 4에서 2로 바꿔 저장하면 2만 다시 조회한다', (tester) async {
        final router = await pumpResult(tester);
        final container = ProviderScope.containerOf(
          tester.element(find.text('오늘은 너 기준')),
        );
        final subscription = container.listen(
          levelPhotoUrlProvider(2),
          (_, _) {},
        );
        addTearDown(subscription.close);
        expect(await container.read(levelPhotoUrlProvider(2).future), isNull);
        expect(lookup.calls, [4, 2]);
        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        await tapAndSettle(tester, find.text('앨범에서 고르기'));
        final slider = find.byType(LevelSlider);
        await tester.ensureVisible(slider);
        final track = tester.getRect(
          find
              .descendant(of: slider, matching: find.byType(GestureDetector))
              .first,
        );
        await tester.tapAt(
          Offset(track.left + 13 + (track.width - 26) / 4, track.center.dy),
        );
        await tester.pump();
        await tapAndSettle(tester, find.text('저장'));

        expect(router.state.name, AppRoute.result.name);
        expect((await photos.fetchAll()).single.level, 2);
        expect(lookup.calls, [4, 2, 2]);
        expect(
          await container.read(levelPhotoUrlProvider(2).future),
          Uri.file('/tmp/picked.jpg').toString(),
        );
        expect(find.text('내 Lv 4 사진이 아직 없어요'), findsOneWidget);
      });

      testWidgets('3장이 찬 레벨을 골라 바꿔서 저장해도 06으로 돌아온다', (tester) async {
        // 레벨 4 칸은 다 찼지만 06의 조회는 비어 있다고 답하는 경우 (목록과 조회가 어긋난 때)
        final router = await pumpResult(
          tester,
          initial: [_photo(1, 4, 1), _photo(2, 4, 2), _photo(3, 4, 3)],
          photoLookup: const NoLevelPhotoLookup(),
        );

        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        await tapAndSettle(tester, find.text('앨범에서 고르기'));
        expect(find.textContaining('이미 3장이 있어요'), findsOneWidget);
        await tapAndSettle(tester, find.bySemanticsLabel('2번째 사진 바꾸기'));
        await tapAndSettle(tester, find.text('바꿔서 저장'));

        expect(router.state.name, AppRoute.result.name);
        final replaced = (await photos.fetchAll()).firstWhere((p) => p.id == 2);
        expect(replaced.thumbUrl, Uri.file('/tmp/picked.jpg').toString());
      });

      testWidgets('08-C에서 뒤로 가면 06으로 돌아오고 다시 불러오지 않는다', (tester) async {
        final router = await pumpResult(tester);

        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        expect(router.state.name, AppRoute.photoSource.name);
        router.pop();
        await tester.pumpAndSettle();

        expect(router.state.name, AppRoute.result.name);
        expect(lookup.calls, [4]);
        expect(find.text('내 사진 등록하기'), findsOneWidget);
      });

      testWidgets('08-D에서 저장하지 않고 뒤로 가면 08-C를 건너뛰고 06으로 돌아온다', (tester) async {
        final router = await pumpResult(tester);

        await tapAndSettle(tester, find.text('내 사진 등록하기'));
        await tapAndSettle(tester, find.text('앨범에서 고르기'));
        router.pop();
        await tester.pumpAndSettle();

        expect(router.state.name, AppRoute.result.name);
        expect(lookup.calls, [4]);
        expect(await photos.fetchAll(), isEmpty);
      });
    });

    testWidgets('내 결과 레벨, 그 레벨 구간 문구, 계산 인원만 보여 준다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/3/result');

      // 을지로 저녁: 나 4, 만든 사람 4 → 가짜 스케일로 결과 4
      expect(find.textContaining('을지로 저녁 ·'), findsOneWidget);
      expect(find.text('오늘은 너 기준'), findsOneWidget);
      expect(find.text('4'), findsOneWidget);
      expect(find.text('꾸밈 레벨 (1~5) · 기념일 데이트'), findsOneWidget);
      expect(find.text('Lv 4'), findsOneWidget);
      expect(find.text('참여자 2명 기준으로 계산했어요'), findsOneWidget);
      // 참여자 목록이나 다른 사람 상태는 보여 주지 않아요 (A-9)
      expect(find.textContaining('만든 사람'), findsNothing);
      expect(find.textContaining('완료'), findsNothing);
    });

    testWidgets('그 레벨의 내 사진이 없으면 [내 사진 등록하기]로 그 레벨의 08-C에 간다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/3/result',
      );

      expect(find.text('내 Lv 4 사진이 아직 없어요'), findsOneWidget);
      await tester.tap(find.text('내 사진 등록하기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.photoSource.name);
      expect(app.router.state.uri.queryParameters['level'], '4');
    });

    testWidgets('홈 카드로 들어오면 [확인]으로 홈에 돌아간다', (tester) async {
      final app = await pumpAppointmentApp(tester, '/home');

      await tester.tap(find.text('을지로 저녁'));
      await tester.pumpAndSettle();
      expect(app.router.state.name, AppRoute.result.name);

      await tester.tap(find.widgetWithText(FilledButton, '확인'));
      await tester.pumpAndSettle();
      expect(app.router.state.name, AppRoute.home.name);
    });

    testWidgets('레벨을 내지 않았는데 결과가 나왔으면 내 결과 대신 안내를 보여 준다', (tester) async {
      final repo = FakeAppointmentRepository.sample()
        ..addSample(
          id: 9,
          title: '동네 산책',
          startsAt: DateTime.now(),
          inviteCode: 'NOSUB9',
          creator: 2,
          levels: {2: 2, 3: 5, 1: null},
          status: AppointmentStatus.resulted,
        );
      await pumpAppointmentApp(
        tester,
        '/home/appointments/9/result',
        repo: repo,
      );

      expect(find.text('레벨을 입력하지 않아서\n내 결과가 없어요'), findsOneWidget);
      expect(find.text('오늘은 너 기준'), findsNothing);
      expect(find.text('내 사진 등록하기'), findsNothing);
      expect(find.text('참여자 2명 기준으로 계산했어요'), findsOneWidget);
    });

    testWidgets('결과가 아직 없는 약속이면 안내와 [레벨 입력하기]를 보여 준다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1/result',
      );

      expect(find.text('아직 결과가 나오지 않았어요'), findsOneWidget);
      await tester.tap(find.widgetWithText(FilledButton, '레벨 입력하기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.levelInput.name);
    });
  });
}
