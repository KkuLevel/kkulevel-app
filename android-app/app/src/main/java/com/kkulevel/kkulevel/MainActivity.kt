package com.kkulevel.kkulevel

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.core.session.SignedInDestination
import com.kkulevel.kkulevel.core.session.signedInDestination
import com.kkulevel.kkulevel.navigation.HomeGraph
import com.kkulevel.kkulevel.navigation.KkuNavigation
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuRoutePlaceholder
import com.kkulevel.kkulevel.feature.extension.ExtensionRoutes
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
import com.kkulevel.kkulevel.feature.feedback.FeedbackRoute
import com.kkulevel.kkulevel.feature.appointment.AppointmentCreateRoute
import com.kkulevel.kkulevel.feature.appointment.AppointmentDetailRoute
import com.kkulevel.kkulevel.feature.appointment.AppointmentJoinRoute
import com.kkulevel.kkulevel.feature.appointment.LevelInputRoute
import com.kkulevel.kkulevel.feature.appointment.LevelWaitingRoute
import com.kkulevel.kkulevel.feature.appointment.ResultRoute
import com.kkulevel.kkulevel.feature.home.HomeRoute
import com.kkulevel.kkulevel.feature.mypage.PhotoRoutes
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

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
            var startup by remember { mutableStateOf<Result<SessionUser?>?>(null) }
            var attempt by remember { mutableIntStateOf(0) }
            LaunchedEffect(attempt) {
                startup = null
                startup = try {
                    Result.success(account.restore())
                } catch (canceled: CancellationException) {
                    throw canceled
                } catch (failure: Exception) {
                    Result.failure(failure)
                }
            }
            val session by sessions.state.collectAsStateWithLifecycle()
            val hasSession = session != null
            val readyForAppointments = session?.user?.let { it.onboarded && !it.nickname.isNullOrBlank() } == true
            var hadSession by rememberSaveable { mutableStateOf(false) }
            KkuTheme {
                val restored = startup
                if (restored == null) {
                    KkuLoadingState()
                    return@KkuTheme
                }
                if (restored.isFailure) {
                    KkuErrorState("로그인 상태를 확인하지 못했어요", { attempt++ })
                    return@KkuTheme
                }
                val startDestination = when (restored.getOrNull()?.let(::signedInDestination)) {
                    SignedInDestination.Home -> HomeGraph
                    SignedInDestination.Nickname -> KkuRoute.Nickname
                    SignedInDestination.Onboarding -> KkuRoute.OnboardingIntro
                    null -> KkuRoute.Login
                }
                KkuNavigation(
                    startDestination = startDestination,
                    shouldAskForNotifications = { notificationPrompt.shouldAsk() },
                    notificationPrompt = { onFinished ->
                        KkuNotificationPermissionSheet(notificationPrompt, push, onFinished)
                    },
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

                        KkuRoute.Home -> HomeRoute(navigator, modifier)
                        KkuRoute.AppointmentCreate -> AppointmentCreateRoute(navigator, modifier)
                        is KkuRoute.AppointmentJoin -> AppointmentJoinRoute(route.inviteCode, navigator, modifier)
                        is KkuRoute.AppointmentDetail -> AppointmentDetailRoute(route.appointmentId, navigator, modifier)
                        is KkuRoute.LevelInput -> LevelInputRoute(route.appointmentId, images, navigator, modifier)
                        is KkuRoute.LevelWaiting -> LevelWaitingRoute(route.appointmentId, navigator, modifier)
                        is KkuRoute.Result -> ResultRoute(route.appointmentId, images, navigator, modifier)
                        is KkuRoute.Feedback -> FeedbackRoute(route.appointmentId, feedback, navigator, modifier)
                        KkuRoute.MyPage, is KkuRoute.PhotoManage, is KkuRoute.PhotoSource, is KkuRoute.PhotoRegister ->
                            PhotoRoutes(route, session?.user, photos, account, images, navigator, modifier)

                        KkuRoute.Notifications, KkuRoute.Friends, KkuRoute.FriendBlocks, KkuRoute.Settings,
                        KkuRoute.ChangeEmail, KkuRoute.ChangePassword, KkuRoute.Terms, KkuRoute.Privacy ->
                            ExtensionRoutes(
                                route,
                                navigator,
                                Modifier.consumeWindowInsets(padding).then(modifier),
                                friendRefreshes = push.friendRequests,
                            )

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
