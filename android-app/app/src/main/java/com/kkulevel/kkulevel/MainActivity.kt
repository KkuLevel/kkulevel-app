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
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var sessions: SessionStore

    @Inject lateinit var push: KkuPushCoordinator

    @Inject lateinit var notificationPrompt: KkuNotificationPrompt

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) push.handleTap(intent)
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
                    if (route is KkuRoute.NotificationPermission) {
                        KkuNotificationPermissionSheet(notificationPrompt, push) {
                            navigator.finishNotificationPrompt(route.appointmentId)
                        }
                    } else {
                        KkuRoutePlaceholder(route, navigator::back, Modifier.padding(padding))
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
