import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_exception.dart';
import 'appointment.dart';
import 'appointment_repository.dart';

/// 내 약속 목록 (03 홈). 약속을 만들거나 바꾼 뒤에는 [refreshAppointments]로 다시 불러요.
final myAppointmentsProvider = FutureProvider<List<AppointmentSummary>>(
  (ref) => ref.watch(appointmentRepositoryProvider).fetchMine(),
  retry: retryOnlyNetworkErrors,
);

/// 약속 하나 (05, 05-B, 10). `ref.watch(appointmentProvider(7))`
final appointmentProvider = FutureProvider.family<AppointmentDetail, int>(
  (ref, id) => ref.watch(appointmentRepositoryProvider).fetch(id),
  retry: retryOnlyNetworkErrors,
);

/// 약속을 만들거나 바꾼 뒤 부르면 홈 목록과 그 약속 화면이 새 값을 다시 불러요.
void refreshAppointments(WidgetRef ref, {int? id}) {
  ref.invalidate(myAppointmentsProvider);
  if (id != null) ref.invalidate(appointmentProvider(id));
}

/// 서버가 답한 에러(403 남의 약속, 404 없는 약속 등)는 다시 해도 같아서 바로 에러 화면을 보여 줘요.
/// 서버에 닿지 못했을 때만 0.2초, 0.4초, 0.8초 뒤에 세 번까지 다시 시도해요.
Duration? retryOnlyNetworkErrors(int retryCount, Object error) {
  if (error is ApiException && !error.isNetworkError) return null;
  if (retryCount >= 3) return null;
  return Duration(milliseconds: 200 << retryCount);
}
