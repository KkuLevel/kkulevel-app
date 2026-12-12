package com.kkulevel.kkulevel.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuTab
import com.kkulevel.kkulevel.core.network.DeviceEndpoints
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.RegisterDevice
import com.kkulevel.kkulevel.core.network.kkuApiCall
import com.kkulevel.kkulevel.core.session.SessionStore
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

const val KKU_APPOINTMENT_CHANNEL = "appointments"

fun pushDestination(screen: String?, rawId: String?): KkuRoute? {
    val id = rawId?.toLongOrNull()?.takeIf { it > 0 } ?: return null
    return when (screen) {
        "level_input" -> KkuRoute.LevelInput(id)
        "result" -> KkuRoute.Result(id)
        "feedback" -> KkuRoute.Feedback(id)
        else -> null
    }
}

/** 푸시를 눌렀을 때 갈 곳이에요. 친구 탭은 [KkuRoute]가 아닌 탭 전환으로 열어요 */
sealed interface PushTarget {
    /** 05 레벨 입력, 06 결과, 07 피드백 */
    data class Route(val route: KkuRoute) : PushTarget

    /** 09 친구 (`friend_request`) */
    data object Friends : PushTarget
}

/** 친구 요청 푸시에는 appointment_id가 없어요. 나머지는 [pushDestination] 규칙을 따라요 */
fun pushTarget(screen: String?, type: String?, rawId: String?): PushTarget? =
    if (screen == "friends" || type == "friend_request") {
        PushTarget.Friends
    } else {
        pushDestination(screen, rawId)?.let(PushTarget::Route)
    }

/** 앱이 켜져 있을 때 스낵바 문구예요. 친구 요청은 제목이 "친구 요청"뿐이라 누가 보냈는지 담긴 본문을 써요 */
fun foregroundPushText(target: PushTarget, title: String?, body: String?): String? =
    when (target) {
        PushTarget.Friends -> body ?: title
        is PushTarget.Route -> title
    }

@EntryPoint
@InstallIn(SingletonComponent::class)
interface KkuPushEntryPoint {
    fun pushCoordinator(): KkuPushCoordinator
}

class KkuFirebaseMessagingService : FirebaseMessagingService() {
    private val coordinator by lazy {
        EntryPointAccessors.fromApplication(application, KkuPushEntryPoint::class.java).pushCoordinator()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        coordinator.sync(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val target = pushTarget(message.data["screen"], message.data["type"], message.data["appointment_id"]) ?: return
        val notification = message.notification
        coordinator.receiveForeground(target, foregroundPushText(target, notification?.title, notification?.body))
    }
}

class KkuPushCoordinator(
    context: Context,
    private val sessions: SessionStore,
    private val devices: DeviceEndpoints,
    private val scope: CoroutineScope,
) {
    private val app = context.applicationContext
    private val manager = NotificationManagerCompat.from(app)
    private var registered: Pair<String, String>? = null
    internal val pendingTap = MutableStateFlow<PushTarget?>(null)
    internal val foreground = MutableSharedFlow<Pair<String, PushTarget>>(extraBufferCapacity = 1)
    private val _friendRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** 앱이 켜져 있을 때 친구 요청 푸시가 오면 알려요. 보고 있는 09 친구 화면이 목록을 다시 받아요 */
    val friendRequests: SharedFlow<Unit> = _friendRequests.asSharedFlow()

    init {
        val channel = NotificationChannel(KKU_APPOINTMENT_CHANNEL, "약속과 친구 요청", NotificationManager.IMPORTANCE_DEFAULT)
        app.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        scope.launch {
            var previous: String? = null
            sessions.state.map { it?.identity }.distinctUntilChanged().collect { current ->
                if (previous != null && current != previous) pendingTap.value = null
                previous = current
            }
        }
    }

    fun notificationsEnabled(): Boolean = manager.areNotificationsEnabled()

    fun isAvailable(): Boolean = FirebaseApp.getApps(app).isNotEmpty()

    fun handleTap(intent: Intent) {
        pushTarget(
            intent.getStringExtra("screen"),
            intent.getStringExtra("type"),
            intent.getStringExtra("appointment_id"),
        )?.let {
            pendingTap.value = it
        }
    }

    fun sync(refreshedToken: String? = null) {
        val owner = sessions.snapshot() ?: return
        if (!isAvailable() || !notificationsEnabled()) return
        scope.launch {
            val token = refreshedToken ?: currentToken() ?: return@launch
            sessions.whileActive(owner) {
                if (registered == (owner.identity to token)) return@whileActive
                try {
                    kkuApiCall { devices.register(RegisterDevice(token, "android")) }
                    registered = owner.identity to token
                } catch (_: KkuApiException) {
                    // A later start or FCM token refresh can retry.
                }
            }
        }
    }

    internal fun receiveForeground(target: PushTarget, text: String?) {
        if (sessions.snapshot() == null) return
        if (target == PushTarget.Friends) _friendRequests.tryEmit(Unit)
        if (text != null) foreground.tryEmit(text to target)
    }

    // The current Spring Boot sender targets registration tokens.
    @Suppress("DEPRECATION")
    suspend fun currentToken(): String? {
        if (!isAvailable()) return null
        return withTimeoutOrNull(5_000) {
            suspendCancellableCoroutine { continuation ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    continuation.resume(if (task.isSuccessful) task.result else null)
                }
            }
        }
    }
}

@Composable
fun KkuPushEffects(coordinator: KkuPushCoordinator, navigator: KkuNavigator, readyForAppointments: Boolean) {
    LaunchedEffect(coordinator, navigator, readyForAppointments) {
        if (!readyForAppointments) return@LaunchedEffect
        coordinator.sync()
        coordinator.pendingTap.collect { target ->
            if (target != null && coordinator.pendingTap.compareAndSet(target, null)) navigator.open(target)
        }
    }
    LaunchedEffect(coordinator, navigator, readyForAppointments) {
        if (!readyForAppointments) return@LaunchedEffect
        coordinator.foreground.collect { (text, target) ->
            if (navigator.showMessage(text, "보기") == SnackbarResult.ActionPerformed) navigator.open(target)
        }
    }
}

/** 약속 푸시는 지금 화면 위에 쌓고, 친구 요청은 탭 바에서 친구 탭을 누를 때처럼 다른 탭의 화면을 저장하고 전환해요 */
internal fun KkuNavigator.open(target: PushTarget) {
    when (target) {
        is PushTarget.Route -> open(target.route)
        PushTarget.Friends -> selectTab(KkuTab.Friends)
    }
}
