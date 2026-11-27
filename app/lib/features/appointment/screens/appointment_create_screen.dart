import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/push/notification_prompt.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/appointment/appointment_repository.dart';
import '../widgets/appointment_form.dart';
import '../widgets/appointment_parts.dart';
import '../widgets/appointment_texts.dart';

/// 04 약속 생성
///
/// MVP는 참여자를 고르지 않아요. 만들고 나면 초대 코드를 10 약속 상세에서 보여 주고 복사해서 공유해요.
/// 첫 약속이면 04-C 알림 권한을 먼저 거쳐요 (`goToAppointmentAfterJoin`).
class AppointmentCreateScreen extends ConsumerWidget {
  const AppointmentCreateScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Scaffold(
      appBar: AppBar(title: const Text('약속 만들기'), centerTitle: false),
      body: AppointmentForm(
        submitLabel: '약속 만들기',
        onSubmit: (title, startsAt, place) async {
          try {
            final created = await ref
                .read(appointmentRepositoryProvider)
                .create(title: title, startsAt: startsAt, place: place);
            refreshAppointments(ref);
            if (context.mounted) {
              await goToAppointmentAfterJoin(context, ref, created.id);
            }
          } on ApiException catch (e) {
            if (context.mounted) {
              showAppointmentMessage(context, appointmentErrorText(e));
            }
          }
        },
      ),
    );
  }
}
