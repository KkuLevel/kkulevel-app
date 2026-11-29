/// 약속 후 피드백의 답이에요. "만나 보니, 상대는 나보다…" (PLAN §3, policy F-2).
///
/// 그룹 전체를 한 번에 평가하고, 상대에게 공개되지 않아요.
enum FeedbackAnswer {
  more('more', '↑', '더 꾸몄어', '상대가 나보다 확실히 더 차려입었어요'),
  similar('similar', '=', '비슷했어', '거의 같은 수준이었어요'),
  less('less', '↓', '덜 꾸몄어', '상대가 나보다 편하게 입었어요');

  const FeedbackAnswer(
    this.apiValue,
    this.symbol,
    this.label,
    this.description,
  );

  /// `POST /feedback`의 `answer` 값.
  final String apiValue;

  /// 선택지 왼쪽 동그라미 안의 기호.
  final String symbol;

  final String label;
  final String description;
}
