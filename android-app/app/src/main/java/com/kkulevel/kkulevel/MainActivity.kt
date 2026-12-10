package com.kkulevel.kkulevel

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.navigation.KkuNavigation
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuRoutePlaceholder
import com.kkulevel.kkulevel.push.KkuNotificationPermissionSheet
import com.kkulevel.kkulevel.push.KkuNotificationPrompt
import com.kkulevel.kkulevel.push.KkuPushCoordinator
import com.kkulevel.kkulevel.push.KkuPushEffects
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.session.SessionRepository
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import com.kkulevel.kkulevel.data.repository.FeedbackRepository
import com.kkulevel.kkulevel.feature.auth.AuthRoutes
import com.kkulevel.kkulevel.feature.auth.AuthSession
import com.kkulevel.kkulevel.feature.auth.PendingInviteCode
import com.kkulevel.kkulevel.feature.auth.social.initKakao
import com.kkulevel.kkulevel.feature.onboarding.OnboardingStore
import com.kkulevel.kkulevel.feature.feedback.FeedbackHome
import com.kkulevel.kkulevel.feature.feedback.FeedbackRoute
import com.kkulevel.kkulevel.feature.mypage.PhotoRoutes
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var sessions: SessionStore

    @Inject lateinit var push: KkuPushCoordinator

    @Inject lateinit var notificationPrompt: KkuNotificationPrompt
    @Inject lateinit var auth: AuthSession
    @Inject lateinit var invite: PendingInviteCode
    @Inject lateinit var onboarding: OnboardingStore
    @Inject lateinit var images: AuthenticatedImages
    @Inject lateinit var photos: PhotoRepository
    @Inject lateinit var feedback: FeedbackRepository
    @Inject lateinit var account: SessionRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) push.handleTap(intent)
        initKakao(applicationContext, BuildConfig.KAKAO_NATIVE_APP_KEY)
        enableEdgeToEdge()
        setContent {
            val session by sessions.state.collectAsStateWithLifecycle()
            val hasSession = session != null
            val readyForAppointments = session?.user?.let { it.onboarded && !it.nickname.isNullOrBlank() } == true
            var hadSession by rememberSaveable { mutableStateOf(false) }
            KkuTheme {
                KkuNavigation(
                    rootEffects = { navigator, appGraphActive ->
                        LaunchedEffect(hasSession) {
                            if (hadSession && !hasSession) navigator.returnToLogin()
                            hadSession = hasSession
                        }
                        KkuPushEffects(push, navigator, readyForAppointments && appGraphActive)
                    },
                ) { route, navigator, padding ->
                    val modifier = Modifier.padding(padding)
                    when (route) {
                        KkuRoute.Login, KkuRoute.Signup, KkuRoute.Nickname, KkuRoute.OnboardingIntro,
                        is KkuRoute.OnboardingRate, KkuRoute.OnboardingDone ->
                            AuthRoutes(route, navigator, this, auth, invite, onboarding, images)

                        KkuRoute.Home -> FeedbackHome(feedback, navigator, modifier)
                        is KkuRoute.Feedback -> FeedbackRoute(route.appointmentId, feedback, navigator, modifier)
                        KkuRoute.MyPage, is KkuRoute.PhotoManage, is KkuRoute.PhotoSource, is KkuRoute.PhotoRegister ->
                            PhotoRoutes(route, session?.user, photos, account, images, navigator, modifier)

                        is KkuRoute.NotificationPermission -> KkuNotificationPermissionSheet(notificationPrompt, push) {
                            navigator.finishNotificationPrompt(route.appointmentId)
                        }

                        else -> KkuRoutePlaceholder(route, navigator::back, modifier)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        push.handleTap(intent)
    }
}
