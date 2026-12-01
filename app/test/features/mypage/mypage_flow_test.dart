import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/shared/photo/level_photo.dart';
import 'package:kkulevel/features/mypage/data/photo_picker.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_repository.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';
import 'package:material_ui/material_ui.dart';

class _FakePicker implements PhotoPicker {
  _FakePicker(this.path);

  final String? path;
  final sources = <PhotoSource>[];

  @override
  Future<String?> pick(PhotoSource source) async {
    sources.add(source);
    return path;
  }
}

LevelPhoto _photo(int id, int level, int slot) => LevelPhoto(
  id: id,
  level: level,
  slot: slot,
  // 없는 파일이라 회색 칸으로 보여요. 화면 흐름만 확인해요
  imageUrl: 'file:///nowhere/$id.jpg',
  thumbUrl: 'file:///nowhere/$id.jpg',
);

void main() {
  late GoRouter router;
  late FakePhotoRepository repo;
  late _FakePicker picker;

  Future<void> pumpMypage(
    WidgetTester tester, {
    List<LevelPhoto> photos = const [],
    String? pickedPath = '/tmp/picked.jpg',
  }) async {
    router = createRouter(initialLocation: '/mypage');
    repo = FakePhotoRepository(photos);
    picker = _FakePicker(pickedPath);
    await tester.binding.setSurfaceSize(const Size(400, 1400));
    addTearDown(() => tester.binding.setSurfaceSize(null));
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          routerProvider.overrideWithValue(router),
          photoRepositoryProvider.overrideWithValue(repo),
          photoPickerProvider.overrideWithValue(picker),
          // 다시 매기기로 가는 02 화면이 기준 착장을 불러와요. 서버 대신 가짜 저장소를 써요
          onboardingRepositoryProvider.overrideWithValue(FakeOnboardingRepository()),
        ],
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  Future<void> tapAndSettle(WidgetTester tester, Finder finder) async {
    await tester.ensureVisible(finder);
    await tester.tap(finder);
    await tester.pumpAndSettle();
  }

  Finder slot(int level, int slot, {required bool empty}) => find
      .bySemanticsLabel('레벨 $level $slot번째 칸, ${empty ? '사진 추가' : '사진 보기'}');

  testWidgets('08-A는 레벨 1~5마다 사진 칸 3개를 보여 준다', (tester) async {
    await pumpMypage(tester, photos: [_photo(1, 2, 1), _photo(2, 2, 3)]);

    for (final level in LevelPhoto.levels) {
      expect(find.text('레벨 $level'), findsOneWidget);
    }
    expect(find.text('2/3'), findsOneWidget);
    expect(slot(2, 1, empty: false), findsOneWidget);
    expect(slot(2, 2, empty: true), findsOneWidget);
    expect(find.text('기준 레벨 다시 매기기'), findsOneWidget);
  });

  testWidgets('다시 매기기는 진입 쿼리를 전달하고 뒤로 가면 마이페이지를 유지한다', (tester) async {
    await pumpMypage(tester, photos: [_photo(1, 2, 1)]);

    await tapAndSettle(tester, find.text('기준 레벨 다시 매기기'));

    expect(router.state.name, AppRoute.onboardingRate.name);
    expect(router.state.uri.queryParameters['from'], 'mypage');
    expect(router.canPop(), isTrue);
    router.pop();
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.mypage.name);
    expect(slot(2, 1, empty: false), findsOneWidget);
  });

  testWidgets('빈 칸 → 08-C 앨범 → 08-D 저장 → 08-A에 사진이 생긴다', (tester) async {
    await pumpMypage(tester);

    await tapAndSettle(tester, slot(4, 1, empty: true));
    expect(router.state.name, AppRoute.photoSource.name);
    await tapAndSettle(tester, find.text('앨범에서 고르기'));
    expect(picker.sources, [PhotoSource.gallery]);
    expect(router.state.name, AppRoute.photoRegister.name);
    expect(router.state.uri.queryParameters['level'], '4');
    // 08-A에서 열면 저장 뒤 연 화면으로 돌아가지 않고 08-A로 가요 (#68)
    expect(router.state.uri.queryParameters['pop_on_save'], isNull);

    await tapAndSettle(tester, find.text('저장'));

    expect(router.state.name, AppRoute.mypage.name);
    expect(slot(4, 1, empty: false), findsOneWidget);
    final saved = await repo.fetchAll();
    expect(saved.single.level, 4);
  });

  testWidgets('사진 고르기를 취소하면 08-C에 그대로 남는다', (tester) async {
    await pumpMypage(tester, pickedPath: null);

    await tapAndSettle(tester, slot(1, 1, empty: true));
    await tapAndSettle(tester, find.text('카메라로 찍기'));

    expect(router.state.name, AppRoute.photoSource.name);
    expect(await repo.fetchAll(), isEmpty);
  });

  testWidgets('08-D: 3장이 찬 레벨이면 바꿀 사진을 골라야 저장된다', (tester) async {
    await pumpMypage(
      tester,
      photos: [_photo(1, 5, 1), _photo(2, 5, 2), _photo(3, 5, 3)],
    );
    router.pushNamed(
      AppRoute.photoRegister.name,
      queryParameters: {'path': '/tmp/new.jpg', 'level': '5'},
    );
    await tester.pumpAndSettle();

    expect(find.textContaining('이미 3장이 있어요'), findsOneWidget);
    final save = find.widgetWithText(FilledButton, '바꿔서 저장');
    expect(tester.widget<FilledButton>(save).onPressed, isNull);

    await tapAndSettle(tester, find.bySemanticsLabel('2번째 사진 바꾸기'));
    await tapAndSettle(tester, find.text('바꿔서 저장'));

    final photos = await repo.fetchAll();
    expect(photos, hasLength(3));
    expect(
      photos.firstWhere((p) => p.id == 2).thumbUrl,
      Uri.file('/tmp/new.jpg').toString(),
    );
  });

  testWidgets('08-B: 삭제를 확인하면 지우고 08-A로 돌아간다', (tester) async {
    await pumpMypage(tester, photos: [_photo(1, 3, 1)]);

    await tapAndSettle(tester, slot(3, 1, empty: false));
    expect(router.state.uri.queryParameters['id'], '1');
    await tapAndSettle(tester, find.text('삭제'));
    // 다이얼로그의 [삭제]
    await tapAndSettle(tester, find.text('삭제').last);

    expect(router.state.name, AppRoute.mypage.name);
    expect(await repo.fetchAll(), isEmpty);
    expect(slot(3, 1, empty: true), findsOneWidget);
  });

  testWidgets('08-B: 레벨 바꾸기는 3장이 찬 레벨을 막고, 고른 레벨의 빈 칸으로 옮긴다', (tester) async {
    await pumpMypage(
      tester,
      photos: [
        _photo(1, 3, 1),
        _photo(2, 1, 1),
        _photo(3, 1, 2),
        _photo(4, 1, 3),
      ],
    );

    await tapAndSettle(tester, slot(3, 1, empty: false));
    await tapAndSettle(tester, find.text('레벨 바꾸기'));
    final full = tester.widget<ListTile>(find.widgetWithText(ListTile, '레벨 1'));
    expect(full.enabled, isFalse);

    await tapAndSettle(tester, find.widgetWithText(ListTile, '레벨 2'));

    final moved = (await repo.fetchAll()).firstWhere((p) => p.id == 1);
    expect((moved.level, moved.slot), (2, 1));
    expect(find.text('레벨 2 사진'), findsOneWidget);
  });
}
