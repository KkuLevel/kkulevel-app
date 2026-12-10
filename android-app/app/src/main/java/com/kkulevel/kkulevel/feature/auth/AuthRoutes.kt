package com.kkulevel.kkulevel.feature.auth

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuOutfitImage
import com.kkulevel.kkulevel.feature.auth.social.GoogleSignInClient
import com.kkulevel.kkulevel.feature.auth.social.KakaoSignInClient
import com.kkulevel.kkulevel.feature.onboarding.DoneViewModel
import com.kkulevel.kkulevel.feature.onboarding.IntroViewModel
import com.kkulevel.kkulevel.feature.onboarding.OnboardingDoneScreen
import com.kkulevel.kkulevel.feature.onboarding.OnboardingIntroScreen
import com.kkulevel.kkulevel.feature.onboarding.OnboardingRateScreen
import com.kkulevel.kkulevel.feature.onboarding.OnboardingStore
import com.kkulevel.kkulevel.feature.onboarding.RateViewModel
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute

@Composable
internal fun AuthRoutes(
    route: KkuRoute,
    navigator: KkuNavigator,
    activity: Context,
    auth: AuthSession,
    invite: PendingInviteCode,
    onboarding: OnboardingStore,
    images: AuthenticatedImages,
) {
    val showDestination: (AuthDestination) -> Unit = { destination ->
        when (destination) {
            AuthDestination.Nickname -> navigator.open(KkuRoute.Nickname)
            AuthDestination.OnboardingIntro -> navigator.open(KkuRoute.OnboardingIntro)
            AuthDestination.Home -> navigator.openHome()
            is AuthDestination.JoinInvite -> {
                navigator.openHome()
                navigator.open(KkuRoute.AppointmentJoin(destination.code))
            }
        }
    }
    when (route) {
        KkuRoute.Login -> LoginScreen(
            viewModel { LoginViewModel(auth, invite) },
            navigator.snackbars,
            signIn = { provider ->
                when (provider) {
                    SocialProvider.KAKAO -> KakaoSignInClient(BuildConfig.KAKAO_NATIVE_APP_KEY).signIn(activity)
                    SocialProvider.GOOGLE -> GoogleSignInClient(BuildConfig.GOOGLE_SERVER_CLIENT_ID).signIn(activity)
                }
            },
            onNavigate = showDestination,
            onSignup = { navigator.open(KkuRoute.Signup) },
        )
        KkuRoute.Signup -> SignupScreen(viewModel { SignupViewModel(auth) }, navigator.snackbars, navigator::back, showDestination)
        KkuRoute.Nickname -> NicknameScreen(viewModel { NicknameViewModel(auth, invite) }, navigator.snackbars, null, showDestination)
        KkuRoute.OnboardingIntro -> OnboardingIntroScreen(viewModel { IntroViewModel(onboarding) }) {
            navigator.open(KkuRoute.OnboardingRate())
        }
        is KkuRoute.OnboardingRate -> OnboardingRateScreen(
            viewModel { RateViewModel(onboarding) },
            navigator.snackbars,
            route.fromMyPage,
            onClose = navigator::back,
            onDone = { navigator.open(KkuRoute.OnboardingDone) },
            onRatedAgain = { navigator.back() },
            outfitImage = { url, description -> KkuOutfitImage(images, url, contentDescription = description) },
        )
        KkuRoute.OnboardingDone -> OnboardingDoneScreen(
            viewModel { DoneViewModel(onboarding, invite) },
            onJoinInvite = { showDestination(AuthDestination.JoinInvite(it)) },
            onCreateAppointment = {
                navigator.openHome()
                navigator.open(KkuRoute.AppointmentCreate)
            },
            onHome = navigator::openHome,
        )
        else -> error("Unexpected auth route: $route")
    }
}
