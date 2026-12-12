package com.kkulevel.kkulevel.feature.mypage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuSectionHeading
import com.kkulevel.kkulevel.core.designsystem.KkuSheetAction
import com.kkulevel.kkulevel.core.designsystem.KkuTabHeader
import com.kkulevel.kkulevel.core.designsystem.KkuTabHeaderTextAction
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText

data class KkuMyPageState(
    val nickname: String?,
    val profileImagePath: String? = null,
    val photos: List<KkuLevelPhoto>? = null,
    val photosError: String? = null,
    val signingOut: Boolean = false,
    val signOutError: String? = null,
)

@Composable
fun KkuMyPage(
    state: KkuMyPageState,
    images: AuthenticatedImages,
    onAddPhoto: (level: Int, slot: Int) -> Unit,
    onManagePhoto: (Long) -> Unit,
    onReassess: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFriends: () -> Unit,
    onSignOut: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        KkuTabHeader("마이") { KkuTabHeaderTextAction("설정", onOpenSettings) }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xl),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Lg), verticalAlignment = Alignment.CenterVertically) {
                val avatar = Modifier.size(56.dp).clip(CircleShape)
                if (state.profileImagePath != null) {
                    KkuAuthenticatedPhoto(images, state.profileImagePath, "프로필 사진", avatar)
                } else {
                    Box(avatar.background(KkuColors.MutedSurface), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.symbol_person_24), "프로필", tint = KkuColors.MutedText)
                    }
                }
                Text(state.nickname?.takeIf(String::isNotBlank) ?: "내 프로필", style = KkuText.Heading)
            }
            KkuSectionHeading("레벨별 내 사진", detail = state.photos?.let { "${it.size}/15 등록" })
            when {
                state.photosError != null -> KkuErrorState(state.photosError, onRetry)
                state.photos == null -> KkuLoadingState()
                else -> for (level in 1..5) {
                    Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                        Text("Lv $level · ${levelLabels[level - 1]}", style = KkuText.Label)
                        Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                            for (slot in 1..3) {
                                val photo = state.photos.find { it.level == level && it.slot == slot }
                                KkuPhotoSlot(images, photo, level, slot, Modifier.weight(1f)) {
                                    if (photo == null) onAddPhoto(level, slot) else onManagePhoto(photo.id)
                                }
                            }
                        }
                    }
                }
            }
            Column {
                HorizontalDivider(color = KkuColors.Divider)
                KkuSheetAction("기준 레벨 다시 매기기", onReassess, icon = R.drawable.symbol_chevron_right_24)
                HorizontalDivider(color = KkuColors.Divider)
                KkuSheetAction("친구 관리", onOpenFriends, icon = R.drawable.symbol_chevron_right_24)
                HorizontalDivider(color = KkuColors.Divider)
                KkuSheetAction("알림 설정", onOpenSettings, icon = R.drawable.symbol_chevron_right_24)
                HorizontalDivider(color = KkuColors.Divider)
                KkuSheetAction("로그아웃", { if (!state.signingOut) onSignOut() })
                state.signOutError?.let { Text(it, style = KkuText.Caption, color = KkuColors.Error) }
            }
        }
    }
}

@Composable
internal fun KkuPhotoSlot(
    images: AuthenticatedImages,
    photo: KkuLevelPhoto?,
    level: Int,
    slot: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KkuRadius.Card)
    Box(
        modifier.aspectRatio(1f).clip(shape).border(1.dp, KkuColors.Border, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            KkuAuthenticatedPhoto(images, photo.thumbUrl, "레벨 $level 사진 $slot", Modifier.fillMaxSize())
        } else {
            Icon(
                painterResource(R.drawable.symbol_add_24), "레벨 $level 사진 $slot 추가",
                Modifier.size(KkuSize.Icon), tint = KkuColors.Hint,
            )
        }
    }
}
