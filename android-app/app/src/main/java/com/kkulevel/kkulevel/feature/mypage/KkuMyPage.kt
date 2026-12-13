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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.kkulevel.kkulevel.core.designsystem.levelLabel

data class KkuMyPageState(
    val nickname: String?,
    val profileImagePath: String? = null,
    val photos: List<KkuLevelPhoto>? = null,
    val photosError: String? = null,
    val signingOut: Boolean = false,
    val signOutError: String? = null,
    val friendCode: MyFriendCodeState = MyFriendCodeState(loading = false),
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
    onCopyFriendCode: (String) -> Unit,
    onShareFriendCode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        KkuTabHeader("마이") { KkuTabHeaderTextAction("설정", onOpenSettings) }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xl),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Lg)) {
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
                if (state.friendCode.loading || state.friendCode.code != null) {
                    // 카드 위 16, 아래 22(기본 20 + 2)는 Figma 값이에요
                    FriendCodeCard(state.friendCode.code, onCopyFriendCode, onShareFriendCode, Modifier.padding(bottom = 2.dp))
                }
            }
            KkuSectionHeading("레벨별 내 사진", detail = state.photos?.let { "${it.size}/15 등록" })
            when {
                state.photosError != null -> KkuErrorState(state.photosError, onRetry)
                state.photos == null -> KkuLoadingState()
                else -> for (level in 1..5) {
                    Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                        Text("Lv $level · ${levelLabel(level)}", style = KkuText.Label)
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
private fun FriendCodeCard(code: String?, onCopy: (String) -> Unit, onShare: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(KkuColors.MutedSurface, RoundedCornerShape(KkuRadius.Card))
            .padding(horizontal = KkuSpacing.Lg, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xxs),
        ) {
            Text("내 친구 코드", style = KkuText.Caption, color = KkuColors.Hint)
            // 불러오는 동안은 자리만 잡아 둬서 카드가 갑자기 커지지 않아요
            Text(
                code ?: "-",
                if (code == null) Modifier.semantics { contentDescription = "불러오는 중" } else Modifier,
                style = KkuText.Heading,
                color = KkuColors.Text,
            )
        }
        if (code != null) {
            FriendCodePill("복사") { onCopy(code) }
            FriendCodePill("공유") { onShare(code) }
        }
    }
}

@Composable
private fun FriendCodePill(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(KkuRadius.Panel)
    // 생김새는 그대로 두고 터치 영역만 48dp로 넓혀요
    Box(
        Modifier.minimumInteractiveComponentSize().clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            Modifier.clip(shape).background(KkuColors.Surface).border(1.dp, KkuColors.Border, shape)
                .padding(horizontal = KkuSpacing.Md, vertical = 6.dp),
            style = KkuText.Caption.copy(fontWeight = FontWeight.Medium),
            color = KkuColors.Text,
        )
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
