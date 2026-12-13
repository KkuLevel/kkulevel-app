package com.kkulevel.kkulevel.feature.mypage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto
import com.kkulevel.kkulevel.core.designsystem.KkuBottomSheet
import com.kkulevel.kkulevel.core.designsystem.KkuCenteredTextButton
import com.kkulevel.kkulevel.core.designsystem.KkuConfirmDialog
import com.kkulevel.kkulevel.core.designsystem.KkuMessageState
import com.kkulevel.kkulevel.core.designsystem.KkuSheetAction
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.levelLabel

@Composable
fun KkuPhotoManage(
    photo: KkuLevelPhoto?,
    photos: List<KkuLevelPhoto>,
    images: AuthenticatedImages,
    onReplace: (KkuLevelPhoto) -> Unit,
    onMove: (photoId: Long, level: Int) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
) {
    KkuBottomSheet(onDismiss = { if (!busy) onClose() }) {
        if (photo == null) {
            KkuMessageState(error ?: "이미 삭제됐거나 찾을 수 없는 사진이에요", actionLabel = "닫기", onAction = onClose)
        } else {
            var delete by rememberSaveable(photo.id) { mutableStateOf(false) }
            var move by rememberSaveable(photo.id) { mutableStateOf(false) }
            Column(
                Modifier.padding(bottom = KkuSpacing.Lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
            ) {
                Text("레벨 사진 관리", style = KkuText.Heading)
                KkuAuthenticatedPhoto(
                    images, photo.imageUrl, "레벨 ${photo.level} 사진",
                    Modifier.fillMaxWidth().aspectRatio(1.4f), ContentScale.Fit,
                )
                Text("Lv ${photo.level} · ${photo.slot}번째 칸", style = KkuText.Caption, color = KkuColors.MutedText)
                error?.let { Text(it, style = KkuText.Caption, color = KkuColors.Error) }
                KkuSheetAction("사진 교체", { if (!busy) onReplace(photo) })
                KkuSheetAction("레벨 바꾸기", { if (!busy) move = true })
                KkuSheetAction("삭제", { if (!busy) delete = true }, destructive = true)
                KkuCenteredTextButton("닫기", { if (!busy) onClose() })
            }
            if (delete) KkuConfirmDialog(
                "사진을 지울까요?", "지운 사진은 되돌릴 수 없어요.", "삭제",
                onConfirm = { delete = false; onDelete(photo.id) },
                onDismiss = { delete = false },
                destructive = true,
            )
            if (move) KkuBottomSheet(onDismiss = { move = false }) {
                Text("어느 레벨로 옮길까요?", style = KkuText.Section)
                for (level in 1..5) {
                    val full = openSlot(photos, level) == null
                    val label = when {
                        level == photo.level -> "Lv $level · 지금 레벨"
                        full -> "Lv $level · 3장이 다 찼어요"
                        else -> "Lv $level · ${levelLabel(level)}"
                    }
                    TextButton(
                        onClick = { move = false; onMove(photo.id, level) },
                        enabled = level != photo.level && !full,
                    ) { Text(label) }
                }
                KkuCenteredTextButton("취소", { move = false })
            }
        }
    }
}
