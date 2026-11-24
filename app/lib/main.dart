import 'package:firebase_core/firebase_core.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'app.dart';
import 'core/push/push_service.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(
    ProviderScope(
      overrides: [
        firebaseReadyProvider.overrideWithValue(await _initFirebase()),
      ],
      child: const KkuLevelApp(),
    ),
  );
}

/// Android는 `android/app/google-services.json`으로 초기화해요.
/// iOS는 아직 설정 파일이 없어서 실패해요. 그때는 푸시만 끄고 앱은 그대로 써요.
Future<bool> _initFirebase() async {
  try {
    await Firebase.initializeApp();
    return true;
  } on Object catch (e) {
    debugPrint(
      'Firebase is not configured; push notifications are disabled: $e',
    );
    return false;
  }
}
