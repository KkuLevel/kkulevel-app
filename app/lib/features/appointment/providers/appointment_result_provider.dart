import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/appointment/appointment_repository.dart';

/// 06 결과. 결과가 나온 뒤에는 바뀌지 않아요 (A-7). `ref.watch(appointmentResultProvider(7))`
final appointmentResultProvider = FutureProvider.family<AppointmentResult, int>(
  (ref, id) => ref.watch(appointmentRepositoryProvider).fetchResult(id),
  retry: retryOnlyNetworkErrors,
);
