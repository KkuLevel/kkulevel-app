import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/theme/app_theme.dart';
import 'package:kkulevel/shared/widgets/level_slider.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  Future<List<int>> pumpSlider(WidgetTester tester, {int? value}) async {
    final changes = <int>[];
    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.light,
        home: Scaffold(
          body: Center(
            child: SizedBox(
              width: 345,
              child: LevelSlider(value: value, onChanged: changes.add),
            ),
          ),
        ),
      ),
    );
    return changes;
  }

  Finder track() => find.byType(GestureDetector).first;

  testWidgets('값이 없을 때 굵은 눈금이 없음', (tester) async {
    await pumpSlider(tester);
    for (var i = 1; i <= 5; i++) {
      final text = tester.widget<Text>(find.text('$i'));
      expect(text.style?.fontWeight, isNot(FontWeight.w700));
    }
  });

  testWidgets('트랙 왼쪽 끝을 누르면 1, 오른쪽 끝을 누르면 5', (tester) async {
    final changes = await pumpSlider(tester);
    final rect = tester.getRect(track());

    await tester.tapAt(rect.centerLeft + const Offset(2, 0));
    await tester.tapAt(rect.centerRight - const Offset(2, 0));
    await tester.tapAt(rect.center);

    expect(changes, [1, 5, 3]);
  });

  testWidgets('선택된 값은 눈금이 굵게 표시', (tester) async {
    await pumpSlider(tester, value: 4);
    final text = tester.widget<Text>(find.text('4'));
    expect(text.style?.fontWeight, FontWeight.w700);
  });

  testWidgets('같은 값을 다시 눌러도 onChanged를 부르지 않음', (tester) async {
    final changes = await pumpSlider(tester, value: 3);
    await tester.tapAt(tester.getRect(track()).center);
    expect(changes, isEmpty);
  });
}
