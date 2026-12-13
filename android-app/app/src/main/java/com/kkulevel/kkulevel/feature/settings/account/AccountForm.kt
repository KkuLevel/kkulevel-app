package com.kkulevel.kkulevel.feature.settings.account

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.feature.settings.SettingsNavBar
import com.kkulevel.kkulevel.feature.settings.SettingsWireframeStyle as Style

/** 12-A·12-B의 틀: 상단 바, 스크롤되는 입력, 맨 아래 [저장] 버튼. 키보드가 올라오면 버튼도 같이 올라가요 */
@Composable
internal fun AccountFormFrame(
    title: String,
    onBack: () -> Unit,
    saveEnabled: Boolean,
    saving: Boolean,
    onSave: () -> Unit,
    message: AccountMessage?,
    onMessageShown: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = message?.let { stringResource(it.textRes()) }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Style.Background,
        contentColor = Style.Text,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(data, containerColor = Style.Background, contentColor = Style.Text)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            SettingsNavBar(title, onBack)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Style.BodyPadding),
            ) {
                Spacer(Modifier.height(Style.FormTop))
                content()
            }
            KkuPrimaryButton(
                label = stringResource(R.string.account_save),
                onClick = onSave,
                enabled = saveEnabled,
                loading = saving,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = Style.BodyPadding, end = Style.BodyPadding, bottom = Style.ButtonBottom),
            )
        }
    }
}

/** 12-A의 지금 이메일. 고칠 수 없는 값이라 입력 칸 대신 회색 칸으로 보여 줘요 */
@Composable
internal fun AccountReadOnlyField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Style.FieldLabelGap),
    ) {
        Text(label, style = KkuText.Label, color = Style.SecondaryText)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Style.FieldHeight)
                .background(Style.ReadOnlyField, RoundedCornerShape(Style.FieldRadius))
                .padding(horizontal = Style.FieldPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                value,
                style = KkuText.Body.copy(fontSize = Style.FieldTextSize),
                color = Style.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AccountNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier = modifier.padding(top = Style.NoteTop),
        style = KkuText.Body.copy(fontSize = Style.NoteSize, lineHeight = Style.DocLineHeight.em),
        color = Style.Gray,
    )
}

@Composable
internal fun AccountFieldGap() {
    Spacer(Modifier.height(Style.FieldGap))
}

@StringRes
private fun AccountMessage.textRes(): Int =
    when (this) {
        AccountMessage.NOT_EMAIL_ACCOUNT -> R.string.account_not_email_account
        AccountMessage.INVALID_REQUEST -> R.string.account_invalid_request
        AccountMessage.NETWORK -> R.string.account_network
        AccountMessage.FAILED -> R.string.account_failed
    }
