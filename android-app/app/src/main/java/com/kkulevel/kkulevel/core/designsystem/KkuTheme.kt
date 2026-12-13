package com.kkulevel.kkulevel.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.R

object KkuColors {
    val Primary = Color(0xFFFF385C)
    val OnPrimary = Color.White
    val Surface = Color.White
    val Text = Color(0xFF222222)
    val SecondaryText = Color(0xFF3F3F3F)
    val MutedText = Color(0xFF6A6A6A)
    val Hint = Color(0xFF929292)
    val Border = Color(0xFFDDDDDD)
    val Divider = Color(0xFFEBEBEB)
    val MutedSurface = Color(0xFFF2F2F2)
    val SubtleSurface = Color(0xFFF7F7F7)
    val DisabledContent = Color(0xFF6A6A6A)
    val DisabledSurface = Color(0xFFEBEBEB)
    val Error = Color(0xFFC13515)
    val Scrim = Color(0x73000000)
}

object KkuSpacing {
    val Xxs = 2.dp
    val Xs = 4.dp
    val Sm = 8.dp
    val Smd = 10.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Screen = 24.dp
    val Xxl = 32.dp
}

object KkuSize {
    val Icon = 24.dp
    val IconSmall = 16.dp
    val TouchTarget = 48.dp
    val Field = 52.dp
    val PrimaryButton = 52.dp
    val SecondaryButton = 48.dp
    val Slider = 28.dp
    val Fab = 56.dp
    val FabElevation = 6.dp
    val PreviewWidth = 393.dp
}

object KkuRadius {
    val Field = 8.dp
    val Badge = 12.dp
    val Card = 14.dp
    val Panel = 16.dp
    val Sheet = 28.dp
    val Pill = RoundedCornerShape(percent = 50)
}

@OptIn(ExperimentalTextApi::class)
private val NotoSansKr = FontFamily(
    Font(R.font.noto_sans_kr, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.noto_sans_kr, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.noto_sans_kr, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

object KkuText {
    val ScreenTitle = text(22, 30, FontWeight.Bold)
    val Heading = text(20, 28, FontWeight.Bold)
    val Section = text(18, 26, FontWeight.Bold)
    val CardTitle = text(16, 24, FontWeight.Bold)
    val Body = text(15, 22)
    val BodySmall = text(13, 19)
    val Caption = text(12, 18)
    val Tab = text(11, 16, FontWeight.Medium)
    val Label = text(13, 19, FontWeight.Medium)
    val Button = text(16, 24, FontWeight.Bold)
    val SecondaryButton = text(15, 22, FontWeight.Medium)
    val Recommendation = text(52, 62, FontWeight.Bold)
    val Score = text(32, 40, FontWeight.Bold)

    private fun text(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = NotoSansKr,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
    )
}

private val KkuScheme = lightColorScheme(
    primary = KkuColors.Primary,
    onPrimary = KkuColors.OnPrimary,
    background = KkuColors.Surface,
    onBackground = KkuColors.Text,
    surface = KkuColors.Surface,
    onSurface = KkuColors.Text,
    surfaceVariant = KkuColors.MutedSurface,
    onSurfaceVariant = KkuColors.MutedText,
    outline = KkuColors.Border,
    outlineVariant = KkuColors.Divider,
    error = KkuColors.Error,
    scrim = KkuColors.Scrim,
)

private val KkuShapes = Shapes(
    small = RoundedCornerShape(KkuRadius.Field),
    medium = RoundedCornerShape(KkuRadius.Card),
    large = RoundedCornerShape(KkuRadius.Panel),
    extraLarge = RoundedCornerShape(KkuRadius.Sheet),
)

private val KkuTypography = Typography(
    headlineSmall = KkuText.ScreenTitle,
    titleLarge = KkuText.Section,
    titleMedium = KkuText.CardTitle,
    bodyLarge = KkuText.Body,
    bodyMedium = KkuText.BodySmall,
    bodySmall = KkuText.Caption,
    labelLarge = KkuText.Button,
    labelMedium = KkuText.Label,
    labelSmall = KkuText.Tab,
)

@Composable
fun KkuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KkuScheme,
        typography = KkuTypography,
        shapes = KkuShapes,
        content = content,
    )
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun KkuThemePreview() {
    KkuTheme {
        Surface {
            Text("꾸레벨", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
