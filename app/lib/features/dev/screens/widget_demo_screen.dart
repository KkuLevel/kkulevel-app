import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_providers.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';

/// 공통 위젯 데모. Figma `_Components (wireframe)`와 나란히 놓고 비교하는 용도예요.
class WidgetDemoScreen extends StatefulWidget {
  const WidgetDemoScreen({super.key});

  @override
  State<WidgetDemoScreen> createState() => _WidgetDemoScreenState();
}

class _WidgetDemoScreenState extends State<WidgetDemoScreen> {
  int? _level;
  int _tab = 0;
  bool _loading = false;
  bool _showError = false;
  final _photoId = TextEditingController(text: '1');

  @override
  void dispose() {
    _photoId.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('위젯 데모')),
      bottomNavigationBar: AppTabBar(
        currentIndex: _tab,
        onTap: (i) => setState(() => _tab = i),
        items: const [
          AppTabItem(
            icon: Icons.home_outlined,
            activeIcon: Icons.home,
            label: '홈',
          ),
          AppTabItem(
            icon: Icons.group_outlined,
            activeIcon: Icons.group,
            label: '친구',
          ),
          AppTabItem(
            icon: Icons.person_outline,
            activeIcon: Icons.person,
            label: '마이',
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.screenHorizontal,
          vertical: AppSpacing.xxxl,
        ),
        children: [
          const _Section('입력칸 · AppTextField'),
          AppTextField(
            label: '라벨',
            hint: 'placeholder',
            helper: '도움말',
            errorText: _showError ? '에러 문구' : null,
          ),
          const SizedBox(height: AppSpacing.m),
          const AppTextField(label: '비밀번호', hint: '8자 이상', obscureText: true),
          TextButton(
            onPressed: () => setState(() => _showError = !_showError),
            child: Text(_showError ? '에러 끄기' : '에러 상태 보기'),
          ),

          const _Section('주 버튼 · AppPrimaryButton'),
          AppPrimaryButton(
            label: '버튼',
            isLoading: _loading,
            onPressed: () async {
              setState(() => _loading = true);
              await Future<void>.delayed(const Duration(seconds: 1));
              if (mounted) setState(() => _loading = false);
            },
          ),
          const SizedBox(height: AppSpacing.m),
          const AppPrimaryButton(label: '비활성', onPressed: null),

          const _Section('보조 버튼 · AppSecondaryButton'),
          AppSecondaryButton(
            label: '버튼',
            icon: const CircleAvatar(
              backgroundColor: AppColors.iconPlaceholder,
            ),
            onPressed: () {},
          ),
          const SizedBox(height: AppSpacing.m),
          AppSecondaryButton(label: '아이콘 없음', onPressed: () {}),

          _Section('레벨 슬라이더 · LevelSlider  (값: ${_level ?? '없음'})'),
          LevelSlider(
            value: _level,
            onChanged: (v) => setState(() => _level = v),
            startLabel: '집 앞 편의점',
            endLabel: '꾸꾸꾸꾸꾸',
          ),
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton(
              onPressed: () => setState(() => _level = null),
              child: const Text('값 없음으로 되돌리기'),
            ),
          ),
          const SizedBox(height: AppSpacing.m),
          const Text('비활성', style: AppTextStyles.helper),
          const LevelSlider(value: 3, onChanged: null),

          const _Section('카드 · AppCard + AppBadge  (약속 카드 조합 예시)'),
          AppCard(
            onTap: () {},
            child: const Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text('약속 이름', style: AppTextStyles.subtitle),
                    AppBadge(label: '결과 나옴'),
                  ],
                ),
                SizedBox(height: AppSpacing.m),
                Text('11.7 (토) 오후 1:00 · 성수', style: AppTextStyles.caption),
                SizedBox(height: AppSpacing.m),
                Text(
                  '민지, 서연',
                  style: TextStyle(
                    fontSize: 13,
                    color: AppColors.textSecondary,
                  ),
                ),
                SizedBox(height: AppSpacing.m),
                Text(
                  '정보',
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w500,
                    color: AppColors.textPrimary,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: AppSpacing.l),
          const Wrap(
            spacing: AppSpacing.s,
            children: [
              AppBadge.muted(label: '#셔츠'),
              AppBadge.muted(label: '#슬랙스'),
              AppBadge.muted(label: '#로퍼'),
            ],
          ),

          const _Section('서버 사진 · AppAuthImage'),
          const Text(
            '로그인한 계정으로 올린 사진 id를 넣어요. 토큰이 없거나 남의 사진이면 회색 칸 + 아이콘이에요.',
            style: AppTextStyles.helper,
          ),
          const SizedBox(height: AppSpacing.m),
          AppTextField(
            label: '사진 id',
            controller: _photoId,
            keyboardType: TextInputType.number,
            onChanged: (_) => setState(() {}),
          ),
          const SizedBox(height: AppSpacing.m),
          Row(
            children: [
              AppAuthImage(
                url: '/photos/${_photoId.text}/thumb',
                width: 96,
                height: 96,
                borderRadius: AppRadius.card,
              ),
              const SizedBox(width: AppSpacing.m),
              Consumer(
                builder: (context, ref, _) => TextButton(
                  onPressed: () => ref.read(authImageCacheProvider).clear(),
                  child: const Text('캐시 지우기 (로그아웃 때 부르는 것)'),
                ),
              ),
            ],
          ),

          const _Section('하단 탭바 · AppTabBar'),
          const Text(
            '이 화면 맨 아래에 있어요. Figma처럼 홈·친구·마이 3개로 보여 줘요.',
            style: AppTextStyles.body,
          ),
        ],
      ),
    );
  }
}

class _Section extends StatelessWidget {
  const _Section(this.title);

  final String title;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(
        top: AppSpacing.xxxl,
        bottom: AppSpacing.l,
      ),
      child: Text(title, style: AppTextStyles.label),
    );
  }
}
