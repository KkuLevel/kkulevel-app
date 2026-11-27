import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'core/push/push_service.dart';
import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';

class KkuLevelApp extends ConsumerStatefulWidget {
  const KkuLevelApp({super.key});

  @override
  ConsumerState<KkuLevelApp> createState() => _KkuLevelAppState();
}

class _KkuLevelAppState extends ConsumerState<KkuLevelApp> {
  @override
  void initState() {
    super.initState();
    // 푸시 탭 처리와 토큰 갱신을 듣기 시작해요. 첫 화면을 그린 뒤라 라우터가 준비돼 있어요
    WidgetsBinding.instance.addPostFrameCallback(
      (_) => unawaited(ref.read(pushServiceProvider).start()),
    );
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title: '꾸레벨',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light,
      scaffoldMessengerKey: ref.watch(scaffoldMessengerKeyProvider),
      routerConfig: ref.watch(routerProvider),
    );
  }
}
