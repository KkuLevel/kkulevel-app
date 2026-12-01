import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:share_plus/share_plus.dart';

/// 초대 문구를 OS 공유 시트(카톡·문자 등)로 보내요. 테스트에서는 가짜로 바꿔 끼워요.
final inviteSharerProvider = Provider<InviteSharer>(
  (ref) => const SharePlusInviteSharer(),
);

abstract interface class InviteSharer {
  /// [origin]은 iPad에서 공유 창을 띄울 위치(누른 버튼)예요. 다른 기기에서는 쓰지 않아요.
  /// 공유 시트를 열지 못하면 예외를 던져요.
  Future<void> share(String text, {Rect? origin});
}

class SharePlusInviteSharer implements InviteSharer {
  const SharePlusInviteSharer();

  @override
  Future<void> share(String text, {Rect? origin}) async {
    // 고르지 않고 닫아도(dismissed) 실패가 아니라서 결과는 보지 않아요
    await SharePlus.instance.share(
      ShareParams(
        text: text,
        subject: '꾸레벨 약속 초대',
        sharePositionOrigin: origin,
      ),
    );
  }
}
