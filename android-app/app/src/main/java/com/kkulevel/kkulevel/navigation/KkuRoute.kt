package com.kkulevel.kkulevel.navigation

import kotlinx.serialization.Serializable

sealed interface KkuRoute {
    @Serializable data object Login : KkuRoute
    @Serializable data object Signup : KkuRoute
    @Serializable data object Nickname : KkuRoute
    @Serializable data object OnboardingIntro : KkuRoute
    @Serializable data class OnboardingRate(val fromMyPage: Boolean = false) : KkuRoute
    @Serializable data object OnboardingDone : KkuRoute
    @Serializable data object Home : KkuRoute
    @Serializable data object AppointmentCreate : KkuRoute
    @Serializable data class AppointmentJoin(val inviteCode: String? = null) : KkuRoute
    @Serializable data class AppointmentDetail(
        val appointmentId: Long,
        val showNotificationPermission: Boolean = false,
    ) : KkuRoute
    @Serializable data class LevelInput(val appointmentId: Long) : KkuRoute
    @Serializable data class LevelWaiting(val appointmentId: Long) : KkuRoute
    @Serializable data class Result(val appointmentId: Long) : KkuRoute
    @Serializable data class Feedback(val appointmentId: Long) : KkuRoute
    @Serializable data object Notifications : KkuRoute
    @Serializable data object Friends : KkuRoute
    @Serializable data object FriendBlocks : KkuRoute
    @Serializable data object MyPage : KkuRoute
    @Serializable data object Settings : KkuRoute
    @Serializable data object ChangeEmail : KkuRoute
    @Serializable data object ChangePassword : KkuRoute
    @Serializable data object Terms : KkuRoute
    @Serializable data object Privacy : KkuRoute
    @Serializable data class PhotoManage(val photoId: Long) : KkuRoute
    @Serializable data class PhotoSource(
        val level: Int,
        val slot: Int = 0,
        val replaceId: Long = 0,
        val returnToResult: Boolean = false,
    ) : KkuRoute

    @Serializable data class PhotoRegister(
        val uri: String,
        val level: Int,
        val slot: Int = 0,
        val replaceId: Long = 0,
        val returnToResult: Boolean = false,
    ) : KkuRoute
}

@Serializable
internal data object HomeGraph

@Serializable
internal data object FriendsGraph

@Serializable
internal data object MyPageGraph

enum class KkuTab { Home, Friends, MyPage }

enum class AppointmentEntry { Created, Joined }

fun appointmentDestination(
    id: Long,
    entry: AppointmentEntry,
    showNotificationPermission: Boolean,
): KkuRoute = when {
    showNotificationPermission -> KkuRoute.AppointmentDetail(id, showNotificationPermission = true)
    entry == AppointmentEntry.Created -> KkuRoute.AppointmentDetail(id)
    else -> KkuRoute.LevelInput(id)
}

/**
 * 약속을 만들거나 참여한 뒤 차례로 여는 화면이에요. 마지막 화면이 보여요.
 * 참여 뒤 여는 05는 아래에 10을 깔아서, 뒤로 가면 10이 나와요. Flutter 앱도 05를 10 아래 경로로 열었어요 (#221).
 */
fun appointmentEntryRoutes(
    id: Long,
    entry: AppointmentEntry,
    showNotificationPermission: Boolean,
): List<KkuRoute> = when (val shown = appointmentDestination(id, entry, showNotificationPermission)) {
    is KkuRoute.LevelInput -> listOf(KkuRoute.AppointmentDetail(id), shown)
    else -> listOf(shown)
}
