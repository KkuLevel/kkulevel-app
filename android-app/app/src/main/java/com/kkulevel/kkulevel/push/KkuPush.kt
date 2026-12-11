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
        val route = pushDestination(message.data["screen"], message.data["appointment_id"]) ?: return
        val title = message.notification?.title ?: return
        coordinator.showForeground(title, route)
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
    internal val pendingTap = MutableStateFlow<KkuRoute?>(null)
    internal val foreground = MutableSharedFlow<Pair<String, KkuRoute>>(extraBufferCapacity = 1)

    init {
        val channel = NotificationChannel(KKU_APPOINTMENT_CHANNEL, "약속과 피드백", NotificationManager.IMPORTANCE_DEFAULT)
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
        pushDestination(intent.getStringExtra("screen"), intent.getStringExtra("appointment_id"))?.let {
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

    internal fun showForeground(title: String, route: KkuRoute) {
        if (sessions.snapshot() != null) foreground.tryEmit(title to route)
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
        coordinator.pendingTap.collect { route ->
            if (route != null && coordinator.pendingTap.compareAndSet(route, null)) navigator.open(route)
        }
    }
    LaunchedEffect(coordinator, navigator, readyForAppointments) {
        if (!readyForAppointments) return@LaunchedEffect
        coordinator.foreground.collect { (title, route) ->
            if (navigator.showMessage(title, "보기") == SnackbarResult.ActionPerformed) navigator.open(route)
        }
    }
}
