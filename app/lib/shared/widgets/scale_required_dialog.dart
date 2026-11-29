import 'package:material_ui/material_ui.dart';

import '../../core/router/app_route.dart';

/// 내 스케일이 필요한 호출부에서 골라 사용해요. 에러 코드만으로 전역 적용하지 않아요.
Future<void> showScaleRequiredDialog(BuildContext context) async {
  final go = await showDialog<bool>(
    context: context,
    builder: (dialogContext) => AlertDialog(
      title: const Text('기준 착장 평가가 필요해요'),
      content: const Text('내 꾸밈 기준이 필요해요. 기준 착장 몇 개에 점수를 매기면 돼요.'),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(dialogContext).pop(false),
          child: const Text('나중에'),
        ),
        TextButton(
          onPressed: () => Navigator.of(dialogContext).pop(true),
          child: const Text('평가하러 가기'),
        ),
      ],
    ),
  );
  if (go == true && context.mounted) context.goRoute(AppRoute.onboardingIntro);
}
