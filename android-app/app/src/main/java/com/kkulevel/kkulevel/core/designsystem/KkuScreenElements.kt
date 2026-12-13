package com.kkulevel.kkulevel.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme

enum class KkuNavigationIcon(@DrawableRes val drawable: Int, val label: String) {
    Back(R.drawable.symbol_arrow_back_24, "뒤로"),
    Close(R.drawable.symbol_close_24, "닫기"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KkuScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    navigation: KkuNavigationIcon = KkuNavigationIcon.Back,
    onNavigate: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    progress: Pair<Int, Int>? = null,
) {
    Column(modifier) {
        TopAppBar(
            title = { Text(title, Modifier.semantics { heading() }, style = KkuText.CardTitle) },
            navigationIcon = {
                if (onNavigate != null) {
                    IconButton(onClick = onNavigate) {
                        Icon(painterResource(navigation.drawable), navigation.label)
                    }
                }
            },
            actions = {
                if (actionLabel != null && onAction != null) {
                    TextButton(onAction) { Text(actionLabel, style = KkuText.Label, color = KkuColors.Text) }
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            expandedHeight = 52.dp,
        )
        progress?.let { (step, count) ->
            require(count > 0 && step in 0..count)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen).semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(step.toFloat(), 0f..count.toFloat())
                },
                horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Xs),
            ) {
                repeat(count) { index ->
                    val color = if (index < step) MaterialTheme.colorScheme.primary else KkuColors.Divider
                    Box(Modifier.weight(1f).height(4.dp).background(color, RoundedCornerShape(2.dp)))
                }
            }
        }
    }
}

@Composable
fun KkuTabHeader(title: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = KkuSize.TouchTarget).padding(horizontal = KkuSpacing.Screen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = KkuText.ScreenTitle)
        action?.invoke()
    }
}

/** 탭 헤더 오른쪽 글자 버튼이에요. 글자는 헤더 여백 끝에 맞추고, 눌리는 영역만 48dp로 넓혀요 */
@Composable
fun KkuTabHeaderTextAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.offset(x = KkuSpacing.Md).heightIn(min = KkuSize.TouchTarget)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = KkuSpacing.Md),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = KkuText.SecondaryButton, color = KkuColors.MutedText)
    }
}

/** 탭 헤더 오른쪽 아이콘 버튼이에요. 아이콘은 헤더 여백 끝에 맞추고, 눌리는 영역만 48dp로 넓혀요 */
@Composable
fun KkuTabHeaderIconAction(@DrawableRes icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.offset(x = KkuSpacing.Md).size(KkuSize.TouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, Modifier.size(KkuSize.Icon))
    }
}

@Composable
fun KkuSectionHeading(title: String, modifier: Modifier = Modifier, detail: String? = null) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = KkuText.Section)
        detail?.let { Text(it, style = KkuText.Caption, color = KkuColors.MutedText) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KkuBottomSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = KkuRadius.Sheet, topEnd = KkuRadius.Sheet),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = KkuColors.Scrim,
        dragHandle = {
            Box(
                Modifier.padding(top = KkuSpacing.Xs, bottom = KkuSpacing.Md)
                    .size(width = 36.dp, height = 4.dp)
                    .background(KkuColors.Border, RoundedCornerShape(2.dp)),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen), content = content)
    }
}

@Composable
fun KkuSheetAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    destructive: Boolean = false,
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else KkuColors.Text
    Row(
        modifier.fillMaxWidth().heightIn(min = KkuSize.TouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(KkuSize.Icon), tint)
        Text(label, style = KkuText.Body, color = tint)
    }
}

@Composable
fun KkuCenteredTextButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick) { Text(label, style = KkuText.Label, color = KkuColors.MutedText) }
    }
}

@Composable
fun KkuConfirmDialog(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String = "취소",
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = KkuText.Section) },
        text = message?.let { { Text(it, style = KkuText.Body) } },
        confirmButton = {
            TextButton(onConfirm) {
                Text(
                    confirmLabel,
                    color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(cancelLabel, color = KkuColors.MutedText) } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(KkuRadius.Panel),
    )
}

@Composable
fun KkuScaleRequiredDialog(onDismiss: () -> Unit, onAssess: () -> Unit) {
    KkuConfirmDialog(
        title = "기준 착장 평가가 필요해요",
        message = "내 꾸밈 레벨 기준을 만들면 이 기능을 사용할 수 있어요.",
        confirmLabel = "평가하러 가기",
        onConfirm = onAssess,
        onDismiss = onDismiss,
        cancelLabel = "나중에",
    )
}

const val KKU_NETWORK_ERROR = "인터넷 연결을 확인해 주세요"

@Composable
fun KkuLoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(32.dp).semantics {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        )
    }
}

@Composable
fun KkuMessageState(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(KkuSpacing.Screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md, Alignment.CenterVertically),
    ) {
        Text(message, style = KkuText.Body, textAlign = TextAlign.Center, color = KkuColors.MutedText)
        if (actionLabel != null && onAction != null) KkuSecondaryButton(actionLabel, onAction)
    }
}

@Composable
fun KkuErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    KkuMessageState(message, modifier, "다시 불러오기", onRetry)
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun KkuScreenElementsPreview() {
    KkuTheme {
        Column {
            KkuScreenHeader("회원가입", onNavigate = {}, navigation = KkuNavigationIcon.Close)
            KkuTabHeader("꾸레벨")
            KkuSectionHeading("다가오는 약속", Modifier.padding(horizontal = KkuSpacing.Screen), detail = "3")
            KkuErrorState(KKU_NETWORK_ERROR, {})
        }
    }
}
