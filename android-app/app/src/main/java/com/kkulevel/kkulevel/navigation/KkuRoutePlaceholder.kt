package com.kkulevel.kkulevel.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader

@Composable
internal fun KkuRoutePlaceholder(route: KkuRoute, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val title =
        when (route) {
            KkuRoute.Login -> "로그인"
            KkuRoute.Signup -> "회원가입"
            KkuRoute.Nickname -> "닉네임 설정"
            KkuRoute.OnboardingIntro -> "기준 착장 평가 안내"
            is KkuRoute.OnboardingRate -> "기준 착장 평가"
            KkuRoute.OnboardingDone -> "기준 착장 평가 완료"
            KkuRoute.Home -> "꾸레벨"
            KkuRoute.AppointmentCreate -> "약속 만들기"
            is KkuRoute.AppointmentJoin -> "초대 수락"
            is KkuRoute.AppointmentDetail -> "약속 상세"
            is KkuRoute.LevelInput -> "꾸밈 레벨 입력"
            is KkuRoute.LevelWaiting -> "레벨 제출 현황"
            is KkuRoute.Result -> "약속 결과"
            is KkuRoute.Feedback -> "피드백"
            KkuRoute.Notifications -> "알림"
            KkuRoute.Friends -> "친구"
            KkuRoute.FriendBlocks -> "차단 목록"
            KkuRoute.MyPage -> "마이"
            KkuRoute.Settings -> "설정"
            KkuRoute.ChangeEmail -> "이메일 변경"
            KkuRoute.ChangePassword -> "비밀번호 변경"
            KkuRoute.Terms -> "서비스 이용약관"
            KkuRoute.Privacy -> "개인정보 처리방침"
            is KkuRoute.PhotoManage -> "레벨 사진 관리"
            is KkuRoute.PhotoSource -> "사진 추가"
            is KkuRoute.PhotoRegister -> "사진 등록"
        }
    val canGoBack = route != KkuRoute.Login && route != KkuRoute.Home && route != KkuRoute.MyPage && route != KkuRoute.Friends
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader(title, onNavigate = onBack.takeIf { canGoBack })
    }
}
