package com.kkulevel.kkulevel.push

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuBottomSheet
import com.kkulevel.kkulevel.core.designsystem.KkuCenteredTextButton
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.notificationDataStore by preferencesDataStore(name = "kkulevel_notification_prompt")
internal const val SNOOZE_MILLIS = 7 * 24 * 60 * 60 * 1000L

internal fun canPrompt(supported: Boolean, allowed: Boolean, asked: Boolean, snoozedUntil: Long, now: Long): Boolean =
    supported && !allowed && !asked && now >= snoozedUntil

class KkuNotificationPrompt(context: Context, private val push: KkuPushCoordinator) {
    private val data = context.applicationContext.notificationDataStore

    suspend fun shouldAsk(now: Long = System.currentTimeMillis()): Boolean {
        val state = data.data.first()
        return canPrompt(
            supported = push.isAvailable() && Build.VERSION.SDK_INT >= 33,
            allowed = push.notificationsEnabled(),
            asked = state[ASKED] ?: false,
            snoozedUntil = state[SNOOZED_UNTIL] ?: 0,
            now = now,
        )
    }

    suspend fun markAsked() {
        data.edit { it[ASKED] = true }
    }

    suspend fun snooze(now: Long = System.currentTimeMillis()) {
        data.edit { it[SNOOZED_UNTIL] = now + SNOOZE_MILLIS }
    }

    private companion object {
        val ASKED = booleanPreferencesKey("asked")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until")
    }
}

@Composable
fun KkuNotificationPermissionSheet(
    prompt: KkuNotificationPrompt,
    push: KkuPushCoordinator,
    onFinished: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) push.sync()
        onFinished()
    }
    KkuBottomSheet(onDismiss = { if (!busy) onFinished() }) {
        KkuNotificationPromptContent(
            busy = busy,
            onEnable = {
                busy = true
                scope.launch {
                    if (Build.VERSION.SDK_INT >= 33) {
                        prompt.markAsked()
                        requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        push.sync()
                        onFinished()
                    }
                }
            },
            onLater = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        prompt.snooze()
                        onFinished()
                    }
                }
            },
        )
    }
}

@Composable
private fun KkuNotificationPromptContent(busy: Boolean, onEnable: () -> Unit, onLater: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = KkuSpacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Lg),
    ) {
        Box(
            Modifier.size(64.dp).background(KkuColors.MutedSurface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.symbol_notifications_24), contentDescription = null)
        }
        Text("결과를 놓치지 않게\n알림을 켜 주세요", style = KkuText.Heading, textAlign = TextAlign.Center)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
            for (reason in listOf("약속에서 참여자가 레벨을 입력했을 때", "모두 입력해서 결과가 나왔을 때", "약속 다음 날 피드백 요청")) {
                Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(20.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(R.drawable.symbol_check_24), contentDescription = null,
                            modifier = Modifier.size(KkuSize.IconSmall), tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Text(reason, style = KkuText.BodySmall)
                }
            }
        }
        KkuPrimaryButton("알림 켜기", onEnable, Modifier.fillMaxWidth(), enabled = !busy)
        KkuCenteredTextButton("나중에", onLater)
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun KkuNotificationPromptPreview() {
    KkuTheme {
        Box(Modifier.padding(KkuSpacing.Screen)) {
            KkuNotificationPromptContent(false, {}, {})
        }
    }
}
