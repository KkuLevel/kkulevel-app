import '../router/app_route.dart';

/// 푸시를 탭했을 때 갈 화면. 서버가 `data`에 넣는 값(docs/internal-api.md §3)을 따라요.
///
/// `{"screen": "result", "appointment_id": "7"}` → 06 결과 (`/home/appointments/7/result`)
///
/// 모르는 값이거나 약속 id가 없으면 `null`이에요 (이동하지 않아요).
/// TODO(api): #19에서 data 형식이 바뀌면 같이 고쳐요.
({AppRoute route, Map<String, String> params})? routeForPush(
  Map<String, String> data,
) {
  final route = switch (data['screen']) {
    'level_input' => AppRoute.levelInput,
    'result' => AppRoute.result,
    'feedback' => AppRoute.feedback,
    _ => null,
  };
  final appointmentId = int.tryParse(data['appointment_id'] ?? '');
  if (route == null || appointmentId == null) return null;
  return (route: route, params: {'appointmentId': '$appointmentId'});
}
