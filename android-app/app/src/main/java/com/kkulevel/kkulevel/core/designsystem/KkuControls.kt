package com.kkulevel.kkulevel.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import kotlin.math.roundToInt

@Composable
fun KkuInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    helper: String? = null,
    errorMessage: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    // 비밀번호 관리자가 채우거나 저장할 칸이면 종류를 알려 줘요
    contentType: ContentType? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(KkuRadius.Field)
    val colors = MaterialTheme.colorScheme
    val borderColor = when {
        errorMessage != null -> colors.error
        focused -> colors.primary
        else -> KkuColors.Border
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
        Text(label, style = KkuText.Label, color = KkuColors.SecondaryText)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            textStyle = KkuText.Body.copy(color = if (enabled) KkuColors.Text else KkuColors.DisabledContent),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = label
                errorMessage?.let { error(it) }
                contentType?.let { this.contentType = it }
            },
            decorationBox = { field ->
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = KkuSize.Field)
                        .background(if (enabled) colors.surface else KkuColors.DisabledSurface, shape)
                        .border((if (focused) 2 else 1).dp, borderColor, shape)
                        .padding(horizontal = KkuSpacing.Lg, vertical = KkuSpacing.Sm),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = KkuText.Body, color = KkuColors.Hint)
                    }
                    field()
                }
            },
        )
        (errorMessage ?: helper)?.let {
            Text(it, style = KkuText.Caption, color = if (errorMessage != null) colors.error else KkuColors.MutedText)
        }
    }
}

@Composable
fun KkuPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val color = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.heightIn(min = KkuSize.PrimaryButton).semantics {
            if (loading) stateDescription = "처리 중"
        },
        shape = RoundedCornerShape(KkuRadius.Field),
        colors = ButtonDefaults.buttonColors(
            containerColor = color.primary,
            contentColor = color.onPrimary,
            disabledContainerColor = if (loading) color.primary else KkuColors.DisabledSurface,
            disabledContentColor = if (loading) color.onPrimary else KkuColors.DisabledContent,
        ),
        contentPadding = PaddingValues(horizontal = KkuSpacing.Lg, vertical = KkuSpacing.Sm),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(KkuSize.IconSmall),
                color = color.onPrimary,
                strokeWidth = 2.dp,
            )
        }
        Text(label, style = KkuText.Button, textAlign = TextAlign.Center, modifier = Modifier.padding(start = if (loading) KkuSpacing.Sm else 0.dp))
    }
}

@Composable
fun KkuSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = KkuSize.SecondaryButton),
        shape = RoundedCornerShape(KkuRadius.Field),
        border = ButtonDefaults.outlinedButtonBorder(enabled).copy(brush = SolidColor(KkuColors.Border)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = KkuColors.Text,
            disabledContentColor = KkuColors.DisabledContent,
        ),
        contentPadding = PaddingValues(horizontal = KkuSpacing.Lg, vertical = KkuSpacing.Sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Smd), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(KkuSize.IconSmall))
            Text(label, style = KkuText.SecondaryButton)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KkuLevelSlider(
    level: Int?,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    require(level == null || level in 1..5)
    var movedDuringGesture by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme
    val trackColor = KkuColors.Divider
    Slider(
        value = (level ?: 3).toFloat(),
        onValueChange = {
            movedDuringGesture = true
            onLevelChange(it.roundToInt())
        },
        onValueChangeFinished = {
            // 미선택 상태에서 가운데 눈금을 눌러도 선택할 수 있게 해요.
            if (level == null && !movedDuringGesture) onLevelChange(3)
            movedDuringGesture = false
        },
        modifier = modifier.semantics { stateDescription = level?.let { "레벨 $it" } ?: "레벨 미선택" },
        enabled = enabled,
        valueRange = 1f..5f,
        steps = 3,
        thumb = {
            Box(
                Modifier.size(KkuSize.Slider)
                    .background(color.surface, CircleShape)
                    .border(1.dp, if (level != null && enabled) color.primary else KkuColors.Hint, CircleShape),
            )
        },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(color = trackColor, cornerRadius = radius)
                val distance = size.width * ((state.value - 1f) / 4f).coerceIn(0f, 1f)
                if (level != null && distance > 0) {
                    val start = if (layoutDirection == LayoutDirection.Rtl) size.width - distance else 0f
                    drawRoundRect(
                        color = if (enabled) color.primary else KkuColors.Hint,
                        topLeft = Offset(start, 0f),
                        size = Size(distance, size.height),
                        cornerRadius = radius,
                    )
                }
                for (step in 1..3) {
                    drawCircle(
                        color = color.surface,
                        radius = 1.dp.toPx(),
                        center = Offset(size.width * step / 4, size.height / 2),
                    )
                }
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun KkuControlsPreview() {
    KkuTheme {
        Column(
            modifier = Modifier.padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
        ) {
            KkuInput("라벨", "", {}, placeholder = "placeholder", helper = "도움말")
            KkuPrimaryButton("버튼", {}, Modifier.fillMaxWidth())
            KkuSecondaryButton("버튼", {}, Modifier.fillMaxWidth(), R.drawable.symbol_check_24)
            KkuLevelSlider(3, {})
        }
    }
}
