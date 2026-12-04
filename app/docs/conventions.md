# Flutter 컨벤션

`app/`에서 화면을 만들 때 지킬 규칙이에요. 이 문서만 보고 자기 화면을 붙일 수 있게 썼어요.
기획은 [`plan/PLAN.md`](../../plan/PLAN.md), API 공통 규칙은 PLAN §5를 보세요.

## 0. 시작하기

| 항목 | 값 |
|---|---|
| Flutter | **3.50.0** (stable). CI도 이 버전이에요 (`.github/workflows/app-ci.yml`) |
| 플랫폼 | Android, iOS |
| 패키지 | `flutter_riverpod`(상태 관리), `go_router`(라우팅), `dio`(HTTP), `flutter_secure_storage`(토큰 저장) |

```sh
cd app
flutter pub get
flutter run                                                    # 서버 주소 기본값 http://localhost:8080
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080     # Android 에뮬레이터에서 내 PC 서버
flutter run --dart-define=FAKE_FEEDBACK=true                   # 피드백 API 없이 07-B 확인 (샘플 약속 1번)
flutter run --dart-define=FAKE_PHOTOS=true                     # 사진 API 없이 08 화면 확인 (기기 안에서만 저장)
flutter run --dart-define=FAKE_APPOINTMENTS=true               # 약속 API 없이 03~10 확인 (샘플 약속 1~3번, 초대 코드 MV4KZ8)
```

- Android 에뮬레이터에서 `localhost`는 에뮬레이터 자기 자신이에요. 내 PC 서버에 붙으려면 `10.0.2.2`를 쓰거나 `adb reverse tcp:8080 tcp:8080`을 한 번 실행해요.
- debug 빌드만 `http://`를 허용해요. 배포 서버는 HTTPS여야 해요.
- Flutter 3.50부터 Material 위젯은 `package:flutter/material.dart`가 아니라 **`package:material_ui/material_ui.dart`** 에서 import해요. 옛 경로는 deprecated라서 `flutter analyze`가 경고를 내요.

PR을 올리기 전에 둘 다 통과해야 해요. CI가 `app/**` 변경마다 똑같이 돌려요.

```sh
flutter analyze   # 경고 0개
flutter test
```

### 개발 메뉴

모든 placeholder 화면 오른쪽 위 아이콘(▦)을 누르면 **개발 메뉴**가 열려요. 모든 화면으로 바로 가는 목록과 **위젯 데모**(공통 위젯 전체)가 있어요.

## 1. 폴더 구조

```
app/lib/
├── main.dart, app.dart        # 진입점. 건드릴 일 거의 없음
├── core/                      # 앱 전체가 쓰는 기반 (손의권 관리)
│   ├── api/                   #   ApiClient, ApiException, 토큰 저장, provider
│   ├── router/                #   AppRoute(화면 목록), app_router(라우트 트리), 탭 셸
│   ├── theme/                 #   AppColors, AppTextStyles, AppSpacing, AppRadius, AppSizes
│   └── config/                #   --dart-define 값 (API_BASE_URL)
├── shared/
│   ├── widgets/               #   공통 위젯 (Figma _Components)
│   └── <도메인>/              #   두 기능 이상이 쓰는 데이터: 모델·repository·provider (appointment/, photo/, feedback/)
└── features/<기능>/           # 기능별 코드
    ├── screens/               #   라우트에 등록되는 화면 (<이름>_screen.dart)
    ├── widgets/               #   그 기능에서만 쓰는 위젯
    ├── data/                  #   모델(fromJson) + repository(API 호출)
    └── providers/             #   Riverpod provider
```

| 기능 폴더 | 화면 | 담당 |
|---|---|---|
| `auth` | 01-A, 01-B | 김준엽 |
| `onboarding` | 02-0, 02, 02-9 | 김준엽 |
| `home` | 03 | 최서준 |
| `appointment` | 04, 04-B, 05, 05-B, 06, 10 | 최서준 |
| `feedback` | 04-C, 07-B | 손의권 |
| `mypage` | 08-A ~ 08-D | 손의권 |
| `dev` | 개발 메뉴, 위젯 데모 | — |

규칙:

- 지금은 `screens/`만 있어요. `widgets/`, `data/`, `providers/`는 필요할 때 만들어요.
- **다른 기능 폴더의 파일을 import하지 않아요.** 두 기능 이상이 쓰게 되면 `shared/`로 옮겨요.
  - 데이터는 `shared/<도메인>/`에 모델·repository·provider를 같이 둬요 (예: `shared/appointment/`).
  - 로그인 사용자·세션·인증 저장소는 `shared/auth/`를 써요. 기존 `features/auth/data/`와 `providers/session_provider.dart`는 import 호환을 위한 export예요.
  - 레벨 사진 조회·관리는 `shared/photo/`의 `PhotoRepository`를 함께 써요. `fetchAll(level: N)`으로 특정 레벨만 조회할 수 있어요.
  - 피드백 데이터·대기 목록 provider는 `shared/feedback/`을 써요. 사진 선택·편집 화면 상태와 피드백 화면 위젯은 각 기능에 남겨요.
  - `shared/widgets/`에는 지금처럼 공통 위젯만 둬요.
- `core/`와 `shared/`를 바꾸면 모두에게 영향이 가요. PR에 손의권을 리뷰어로 넣어요.
- 화면 하나가 길어지면(300줄 정도) 부분을 `widgets/`로 나눠요.

## 2. 새 화면 추가하기

MVP 화면 18개는 이미 placeholder로 등록돼 있어요. **자기 화면 파일을 열어서 `PlaceholderScreen`을 실제 UI로 바꾸면 돼요.**
예: 03 홈 → `lib/features/home/screens/home_screen.dart`

새 화면을 하나 더 만들 때(확장 화면, 시트 대신 화면 등)만 아래 순서를 따라요.

### ① `AppRoute`에 추가 · `lib/core/router/app_route.dart`

```dart
enum AppRoute {
  // ...
  friends('09', '친구 목록', '/friends'),
  //       ^ Figma 화면 번호 = go_router 이름
  //              ^ 화면 이름 (Figma 프레임 이름)
  //                          ^ path. '/'로 시작하면 최상위, 아니면 부모 경로 뒤에 붙어요
}
```

경로에 `:appointmentId`가 있으면 `needsAppointmentId` 집합에도 넣어요.

### ② 화면 파일 만들기 · `lib/features/<기능>/screens/<이름>_screen.dart`

```dart
import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';

/// 09 친구 목록
class FriendsScreen extends StatelessWidget {
  const FriendsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('친구')),
      body: const Padding(
        padding: EdgeInsets.symmetric(horizontal: AppSpacing.screenHorizontal),
        child: Text('...'),
      ),
    );
  }
}
```

### ③ 라우트 트리에 등록 · `lib/core/router/app_router.dart`

알맞은 부모 아래에 넣어요. 파일 위쪽 주석에 전체 트리가 있어요.

```dart
_route(AppRoute.friends, (_) => const FriendsScreen()),
```

- 탭 화면(03 홈, 08-A 마이) 아래의 상세 화면은 `route(...)`(소문자, 탭바를 덮음)로 등록해요.
- path 파라미터는 `GoRouterState`에서 꺼내서 생성자로 넘겨요: `(s) => ResultScreen(appointmentId: _id(s))`

### ④ 이동하기

문자열 경로를 직접 쓰지 말고 `AppRoute`로 이동해요.

```dart
context.pushRoute(AppRoute.appointmentCreate);                    // 위에 쌓기 (뒤로 가기 가능)
context.goRoute(AppRoute.home);                                   // 경로대로 스택 새로 만들기
context.goRoute(AppRoute.result, params: {'appointmentId': '7'}); // → /home/appointments/7/result
context.pop();                                                    // 뒤로
```

| 상황 | 쓸 것 |
|---|---|
| 상세로 들어가기, 입력 화면 열기 | `pushRoute` |
| 로그인 완료 → 홈, 제출 완료 → 대기, 로그아웃 | `goRoute` (뒤로 가기로 돌아오면 안 될 때) |
| 푸시 알림 탭 → 화면 이동 | `goRoute` (`data.screen` → `AppRoute`) |

### ⑤ 확인

`flutter test`의 라우터 테스트가 `AppRoute`의 모든 화면을 한 번씩 열어 봐요. 등록을 빠뜨리면 여기서 실패해요.

## 3. 공통 위젯과 테마

색·글자·간격은 **직접 숫자를 쓰지 말고** `core/theme`의 상수를 써요. Figma 값을 그대로 옮겨 둔 거라서 디자인이 바뀌면 상수만 고치면 돼요.

```dart
import '../../../core/theme/app_theme.dart';   // AppColors, AppTextStyles, AppSpacing, AppRadius, AppSizes 다 들어 있어요

Text('이 착장은 내 기준 몇 점?', style: AppTextStyles.title)
const SizedBox(height: AppSpacing.l)
Container(color: AppColors.surfaceMuted)
```

| 위젯 | Figma | 용도 |
|---|---|---|
| `AppTextField` | WF/Input | 라벨 + 입력칸 + 도움말/에러 |
| `AppPrimaryButton` | WF/Button/Primary | 화면 하단 주 동작. `isLoading` 지원 |
| `AppSecondaryButton` | WF/Button/Secondary | 보조 동작, 소셜 로그인 (`icon`) |
| `LevelSlider` | WF/Slider | 꾸밈 레벨 1~5. `value: null`이면 "아직 안 고름" |
| `AppTabBar` | WF/TabBar | 하단 탭. `MainShell`이 이미 그려요 |
| `AppCard`, `AppBadge` | WF/Appointment Card | 카드 틀, 상태 뱃지 / 태그 칩 |
| `AppAuthImage` | — | 서버 사진(`image_url`, `thumb_url`). base URL과 토큰을 붙여 받고 캐시해요. 불러오는 중·실패 칸 포함 |

```dart
import '../../../shared/widgets/widgets.dart';

LevelSlider(
  value: _level,                                // int?, 처음엔 null
  onChanged: (v) => setState(() => _level = v),
  startLabel: '집 앞 편의점',
  endLabel: '꾸꾸꾸꾸꾸',
)
```

Figma에 없어서 임시로 정한 값(에러 색, 비활성 버튼, 탭 활성 색, 폰트 파일 등)은 `TODO(design)` 주석으로 표시했어요. 디자인이 정해지면 그 상수만 바꿔요.

## 4. API 호출

모든 HTTP 요청은 `ApiClient` 하나를 거쳐요. 공통 규칙(PLAN §5)이 여기에 다 들어 있어서 화면에서 신경 쓸 게 없어요.

| 규칙 | ApiClient가 해 주는 것 |
|---|---|
| base URL | `--dart-define=API_BASE_URL`(기본 `http://localhost:8080`) 앞에 붙임 |
| 인증 | 저장된 토큰을 `Authorization: Bearer <token>`으로 자동 첨부. 이메일 로그인(`/auth/login`)·회원가입(`/auth/signup`)과 소셜 로그인(`/auth/oauth/**`)에는 붙이지 않음. `/auth/logout` 등 나머지 auth 요청에는 붙임 |
| 401 | 토큰을 붙인 요청이 401이면 토큰을 지우고 01-A 로그인으로 이동. 이메일·소셜 로그인 및 회원가입 실패(공개 인증 경로의 401)는 기기에 예전 토큰이 남아 있어도 그대로 에러로 줌 |
| 에러 `{"error": {"code", "message"}}` | `ApiException(statusCode, code, message)`로 바꿔서 던짐. 네트워크 실패는 `statusCode == null`, `code == 'NETWORK_ERROR'` |
| 목록 `{"items": [...]}` | `getItems(path, Model.fromJson)` |
| 필드 `snake_case` | 변환하지 않아요. `fromJson`에서 `json['appointment_id']`처럼 그대로 읽어요 |

**화면에서 `ApiClient`를 직접 부르지 않아요.** 기능마다 repository를 하나 만들고, 화면은 provider를 통해 repository를 써요.

### 모델 · `features/<기능>/data/<이름>.dart`

Dart 필드는 `camelCase`, JSON 키는 `snake_case` 그대로 읽어요.

```dart
class LevelPhoto {
  const LevelPhoto({
    required this.id,
    required this.level,
    required this.slot,
    required this.thumbUrl,
  });

  factory LevelPhoto.fromJson(Map<String, dynamic> json) => LevelPhoto(
        id: json['id'] as int,
        level: json['level'] as int,
        slot: json['slot'] as int,
        thumbUrl: json['thumb_url'] as String,
      );

  final int id;
  final int level;
  final int slot;
  final String thumbUrl;
}
```

### repository · `features/<기능>/data/<기능>_repository.dart`

```dart
import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';
import 'level_photo.dart';

final photoRepositoryProvider = Provider<PhotoRepository>(
  (ref) => PhotoRepository(ref.watch(apiClientProvider)),
);

class PhotoRepository {
  PhotoRepository(this._api);

  final ApiClient _api;

  /// GET /photos?level=N → {"items": [...]}
  Future<List<LevelPhoto>> fetchPhotos({int? level}) => _api.getItems(
        '/photos',
        LevelPhoto.fromJson,
        query: {'level': ?level},
      );

  /// POST /photos (multipart)
  Future<LevelPhoto> upload({required int level, required String filePath}) async {
    final body = await _api.post(
      '/photos',
      data: FormData.fromMap({
        'level': level,
        'file': await MultipartFile.fromFile(filePath),
      }),
    );
    return ApiClient.parseObject(body, LevelPhoto.fromJson);
  }

  /// DELETE /photos/{id}
  Future<void> delete(int id) => _api.delete('/photos/$id');
}
```

### 로그인 후 토큰 저장 (auth)

```dart
// provider별 요청 본문(loginRequest)은 auth의 소셜 로그인 계약을 따라요.
final body = await api.post('/auth/oauth/$provider', data: loginRequest);
await ref.read(tokenStorageProvider).writeToken((body as Map)['access_token'] as String);
```

로그아웃 순서:

1. `DELETE /devices` (본문 `{token}`)로 이 기기의 푸시 토큰 해제. 인증이 필요해서 토큰을 지우기 **전에** 불러요
2. `ref.read(tokenStorageProvider).deleteToken()`
3. `await ref.read(authImageCacheProvider).clear()`: 사진 캐시 지우기. 캐시 키에 토큰이 들어가지 않아서, 안 지우면 같은 기기에서 다음에 로그인한 사람에게 이전 사용자의 사진이 보여요
4. `context.goRoute(AppRoute.login)`

토큰이 만료돼서(401) 로그인 화면으로 가는 경우는 `dioProvider`가 2·3을 대신 해요.

### 에러 처리

```dart
try {
  await ref.read(photoRepositoryProvider).upload(level: 3, filePath: path);
} on ApiException catch (e) {
  final text = switch (e.code) {
    'PHOTO_SLOT_FULL' => '이 레벨에는 사진이 3장까지예요',
    ApiErrorCode.network => '인터넷 연결을 확인해 주세요',
    _ => '잠시 후 다시 시도해 주세요',
  };
  if (context.mounted) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(text)));
  }
}
```

- 분기는 `e.code`(서버가 정한 에러 코드)로 해요. `e.message`는 개발자용이라 사용자에게 그대로 보여 주지 않아요.
- 401은 `ApiClient`가 처리하니까 화면에서 따로 처리하지 않아도 돼요.

### 서버가 아직 없을 때

repository 메서드에서 가짜 데이터를 돌려주고 `// TODO(api): 서버 붙이면 교체` 주석을 달아요. 화면 코드는 그대로 두고 repository만 바꾸면 돼요.

### 푸시 알림 (`core/push/`)

FCM 토큰 등록과 푸시 탭 처리는 `pushServiceProvider`가 해요. 앱을 켜면 `KkuLevelApp`이 알아서 시작해요. 다른 기능에서는 아래 세 군데만 부르면 돼요.

| 언제 | 부를 것 | 담당 |
|---|---|---|
| 약속을 만들거나(04) 참여한(04-B) 직후 | `await goToAppointmentAfterJoin(context, ref, appointmentId)` · 필요하면 04-C를 거쳐 10으로 가요 | 최서준 |
| 로그인 성공 직후 | `await ref.read(pushServiceProvider).syncToken()` · 이미 알림을 허용한 기기면 토큰을 등록해요 | 김준엽 |
| 로그아웃 (토큰을 지우기 **전**) | `await ref.read(pushServiceProvider).unregister()` · `DELETE /devices` | 김준엽 |

- 푸시를 탭하면 서버가 넣은 `data.screen`(`level_input`, `result`, `feedback`)에 맞는 화면으로 `go`해요 (`push_routes.dart`).
- 앱이 켜져 있을 때 온 푸시는 SnackBar로 보여 줘요.
- Firebase 초기화에 실패하면(지금은 iOS) 푸시만 꺼지고 나머지는 그대로 동작해요. 테스트도 Firebase 없이 돌아요 (`pushMessagingProvider`를 가짜로 바꿔 끼워요).
- 개발 메뉴 맨 위에 이 기기의 FCM 토큰이 있어요. 눌러서 복사한 뒤 Firebase 콘솔 → Messaging → 테스트 메시지 전송에 붙여 넣어요.

## 5. 상태 관리 (Riverpod)

| 상황 | 쓸 것 |
|---|---|
| 화면 안에서만 쓰는 값 (입력 중인 텍스트, 슬라이더 값, 탭 선택) | `StatefulWidget` + `setState` |
| 서버에서 읽어 오는 데이터 (읽기만) | `FutureProvider` |
| 서버 데이터를 읽고 + 바꾸기 (추가, 삭제, 제출) | `AsyncNotifierProvider` |
| 여러 화면이 같이 보는 값 (로그인한 사용자 등) | `NotifierProvider` 또는 `AsyncNotifierProvider` |

provider는 `features/<기능>/providers/`에 둬요. 이름은 `<무엇>Provider`.

### 읽기만 하는 데이터 · `FutureProvider`

```dart
/// 레벨별 내 사진. `ref.watch(levelPhotosProvider(3))`
final levelPhotosProvider = FutureProvider.family<List<LevelPhoto>, int>(
  (ref, level) => ref.watch(photoRepositoryProvider).fetchPhotos(level: level),
);
```

```dart
class LevelPhotosRow extends ConsumerWidget {
  const LevelPhotosRow({super.key, required this.level});

  final int level;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final photos = ref.watch(levelPhotosProvider(level));
    return photos.when(
      data: (items) => Row(
        children: [for (final p in items) AppAuthImage(url: p.thumbUrl, width: 64, height: 64)],
      ),
      loading: () => const CircularProgressIndicator(),
      error: (e, _) => Text(e is ApiException ? e.code : '불러오지 못했어요'),
    );
  }
}
```

### 읽고 바꾸는 데이터 · `AsyncNotifierProvider`

```dart
final myPhotosProvider = AsyncNotifierProvider<MyPhotosNotifier, List<LevelPhoto>>(
  MyPhotosNotifier.new,
);

class MyPhotosNotifier extends AsyncNotifier<List<LevelPhoto>> {
  PhotoRepository get _repo => ref.read(photoRepositoryProvider);

  @override
  Future<List<LevelPhoto>> build() => _repo.fetchPhotos();

  Future<void> delete(int id) async {
    await _repo.delete(id);                     // 실패하면 ApiException이 화면까지 올라가요
    state = AsyncData([
      for (final p in state.value ?? const <LevelPhoto>[])
        if (p.id != id) p,
    ]);
  }

  /// 당겨서 새로고침 등
  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(_repo.fetchPhotos);
  }
}
```

화면에서는 읽을 때 `ref.watch`, 버튼 눌러서 바꿀 때 `ref.read`:

```dart
final photos = ref.watch(myPhotosProvider);
// ...
onPressed: () => ref.read(myPhotosProvider.notifier).delete(photo.id),
```

- `build()` 안에서는 `ref.watch`, 콜백(버튼 등) 안에서는 `ref.read`.
- 테스트에서는 `ProviderScope(overrides: [photoRepositoryProvider.overrideWithValue(FakePhotoRepository())])`로 가짜 repository를 끼워요.

## 6. 네이밍

| 대상 | 규칙 | 예 |
|---|---|---|
| 파일 | `snake_case.dart` | `level_input_screen.dart` |
| 화면 클래스 | `<이름>Screen` | `LevelInputScreen` |
| 화면 파일 | `<이름>_screen.dart`, `screens/` 안 | `screens/level_input_screen.dart` |
| 공통 위젯 | `App<이름>` (Figma 컴포넌트 대응) | `AppPrimaryButton`, `AppCard` |
| 라우트 | `AppRoute.<camelCase>`, 이름 = Figma 화면 번호 | `AppRoute.levelInput` (`'05'`) |
| provider | `<무엇>Provider` | `myPhotosProvider`, `photoRepositoryProvider` |
| Notifier | `<무엇>Notifier` | `MyPhotosNotifier` |
| repository | `<기능>Repository` | `PhotoRepository` |
| 모델 | 단수 명사, `fromJson` 팩토리 | `LevelPhoto`, `Appointment` |
| Dart 필드 | `camelCase` | `thumbUrl` ← JSON `thumb_url` |
| 화면 클래스 doc 주석 | `/// <화면 번호> <화면 이름>` | `/// 05 레벨 입력` |
| TODO | `TODO(분류): 내용` | `TODO(design)`, `TODO(api)` |

## 7. 커밋·PR

- 브랜치, 커밋 메시지, 리뷰·병합 규칙은 루트 [README의 협업 규칙](../../README.md#협업-규칙)을 따라요. 앱 작업의 영역 이름은 `app`이에요.
- PR 전에 `flutter analyze`, `flutter test` 통과. 위젯이 들어간 화면이면 스크린샷을 PR에 붙여요.
- `core/`, `shared/` 변경은 손의권 리뷰.
