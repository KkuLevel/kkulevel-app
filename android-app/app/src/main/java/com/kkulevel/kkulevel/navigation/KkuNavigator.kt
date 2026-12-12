package com.kkulevel.kkulevel.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavDestination.Companion.hasRoute
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class KkuNavigator internal constructor(
    private val controller: NavHostController,
    internal val snackbars: SnackbarHostState,
    private val scope: CoroutineScope,
    private val shouldAskForNotifications: suspend () -> Boolean,
) {
    fun open(route: KkuRoute) {
        controller.navigate(route) { launchSingleTop = true }
    }

    fun back() {
        controller.popBackStack()
    }

    /**
     * 지금 화면을 닫고 돌아간 화면 위에 [message]를 스낵바로 띄워요.
     * 닫힌 화면의 코루틴은 취소되니 내비게이션 범위에서 띄워요
     */
    fun backWithMessage(message: String) {
        controller.popBackStack()
        scope.launch {
            snackbars.currentSnackbarData?.dismiss()
            snackbars.showSnackbar(message)
        }
    }

    fun openHome() {
        controller.navigate(HomeGraph) {
            popUpTo(controller.graph.id) { inclusive = true }
        }
    }

    fun returnToLogin() {
        controller.clearBackStack<HomeGraph>()
        controller.clearBackStack<MyPageGraph>()
        controller.clearBackStack<FriendsGraph>()
        controller.clearBackStack<KkuRoute.Home>()
        controller.clearBackStack<KkuRoute.MyPage>()
        controller.navigate(KkuRoute.Login) {
            popUpTo(controller.graph.id) { inclusive = true }
        }
    }

    /**
     * 11 알림 목록에서 09 친구로 가요. 알림은 홈 탭 안에 있어서 먼저 닫아야 홈 탭을 다시 열 때 알림이 남지 않아요.
     * 친구 요청 푸시는 이것 대신 [selectTab]을 써요
     */
    fun openFriendsFromNotifications() {
        controller.popBackStack<KkuRoute.Notifications>(inclusive = true)
        selectTab(KkuTab.Friends)
    }

    /**
     * 탭 바와 친구 요청 푸시가 [tab]을 열어요. 다른 탭에 쌓인 화면은 저장했다가 그 탭으로 돌아올 때 복원해요.
     * 이미 [tab] 안이면 [resetIfCurrent]일 때 탭의 첫 화면으로 돌아가요
     */
    fun selectTab(tab: KkuTab, resetIfCurrent: Boolean = true) {
        val insideTab = controller.currentDestination?.hierarchyHasTab(tab) == true
        if (insideTab) {
            if (resetIfCurrent) {
                when (tab) {
                    KkuTab.Home -> controller.popBackStack<KkuRoute.Home>(inclusive = false)
                    KkuTab.Friends -> controller.popBackStack<KkuRoute.Friends>(inclusive = false)
                    KkuTab.MyPage -> controller.popBackStack<KkuRoute.MyPage>(inclusive = false)
                }
            }
            return
        }
        val options: NavOptionsBuilder.() -> Unit = {
            popUpTo<KkuRoute.Home> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        when (tab) {
            KkuTab.Home -> controller.navigate(HomeGraph, options)
            KkuTab.Friends -> controller.navigate(FriendsGraph, options)
            KkuTab.MyPage -> controller.navigate(MyPageGraph, options)
        }
    }

    suspend fun afterAppointmentEntry(id: Long, entry: AppointmentEntry) {
        val showNotificationPermission = try {
            shouldAskForNotifications()
        } catch (_: IOException) {
            false
        }
        afterAppointmentEntry(id, entry, showNotificationPermission)
    }

    fun afterAppointmentEntry(id: Long, entry: AppointmentEntry, showNotificationPermission: Boolean) {
        val routes = appointmentEntryRoutes(id, entry, showNotificationPermission)
        controller.navigate(routes.first()) {
            when (entry) {
                AppointmentEntry.Created -> popUpTo<KkuRoute.AppointmentCreate> { inclusive = true }
                AppointmentEntry.Joined -> popUpTo<KkuRoute.AppointmentJoin> { inclusive = true }
            }
            launchSingleTop = true
        }
        routes.drop(1).forEach { route -> controller.navigate(route) { launchSingleTop = true } }
    }

    fun finishPhotoRegistration(route: KkuRoute.PhotoRegister, level: Int) {
        require(level in 1..5)
        if (route.returnToResult) {
            val result = controller.getBackStackEntry<KkuRoute.Result>()
            result.savedStateHandle[SAVED_PHOTO_LEVEL] = level
            controller.popBackStack<KkuRoute.Result>(inclusive = false)
        } else {
            controller.popBackStack<KkuRoute.MyPage>(inclusive = false)
        }
    }

    fun savedPhotoLevel(): StateFlow<Int?> = controller.getBackStackEntry<KkuRoute.Result>()
        .savedStateHandle.getStateFlow(SAVED_PHOTO_LEVEL, null)

    fun consumeSavedPhotoLevel() {
        controller.getBackStackEntry<KkuRoute.Result>().savedStateHandle.set<Int?>(SAVED_PHOTO_LEVEL, null)
    }

    suspend fun showMessage(message: String, actionLabel: String? = null) =
        snackbars.showSnackbar(message, actionLabel = actionLabel)

    private companion object {
        const val SAVED_PHOTO_LEVEL = "saved_photo_level"
    }
}

internal fun androidx.navigation.NavDestination.hierarchyHasTab(tab: KkuTab): Boolean {
    var node: androidx.navigation.NavDestination? = this
    while (node != null) {
        when (tab) {
            KkuTab.Home -> if (node.hasRoute<HomeGraph>()) return true
            KkuTab.Friends -> if (node.hasRoute<FriendsGraph>()) return true
            KkuTab.MyPage -> if (node.hasRoute<MyPageGraph>()) return true
        }
        node = node.parent
    }
    return false
}
