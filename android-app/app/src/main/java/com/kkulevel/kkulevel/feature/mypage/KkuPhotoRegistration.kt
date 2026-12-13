package com.kkulevel.kkulevel.feature.mypage

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.core.designsystem.KkuBottomSheet
import com.kkulevel.kkulevel.core.designsystem.KkuCenteredTextButton
import com.kkulevel.kkulevel.core.designsystem.KkuLevelSlider
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuNavigationIcon
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSheetAction
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.levelLabel
import java.io.File
import java.io.IOException

@Composable
fun KkuPhotoSource(
    onPicked: (Uri) -> Unit,
    onClose: () -> Unit,
    replacing: Boolean = false,
    busy: Boolean = false,
    uploadError: String? = null,
) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val album = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPicked)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri?.let(Uri::parse)
        cameraUri = null
        if (uri != null) {
            if (saved) onPicked(uri) else context.contentResolver.delete(uri, null, null)
        }
    }
    if (busy) {
        KkuLoadingState()
        return
    }
    KkuBottomSheet(onDismiss = onClose) {
        Text(if (replacing) "사진 교체" else "사진 추가", style = KkuText.Heading)
        KkuSheetAction(
            "카메라로 촬영",
            onClick = {
                var file: File? = null
                try {
                    val folder = File(context.cacheDir, "level-camera").apply { mkdirs() }
                    file = File.createTempFile("photo-", ".jpg", folder)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    cameraUri = uri.toString()
                    error = null
                    camera.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    file?.delete()
                    cameraUri = null
                    error = "카메라 앱을 열 수 없어요"
                } catch (_: IOException) {
                    file?.delete()
                    cameraUri = null
                    error = "사진을 저장할 수 없어요"
                } catch (_: IllegalArgumentException) {
                    file?.delete()
                    cameraUri = null
                    error = "카메라 파일 설정을 확인해 주세요"
                }
            },
            icon = R.drawable.symbol_photo_camera_24,
        )
        KkuSheetAction(
            "앨범에서 선택",
            onClick = { album.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            icon = R.drawable.symbol_photo_library_24,
        )
        (error ?: uploadError)?.let { Text(it, color = KkuColors.Error) }
        KkuCenteredTextButton("취소", onClose)
    }
}

@Composable
fun KkuPhotoRegistration(
    route: KkuRoute.PhotoRegister,
    photos: List<KkuLevelPhoto>,
    images: AuthenticatedImages,
    onSave: (uri: Uri, level: Int, slot: Int?, replaceId: Long?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    error: String? = null,
) {
    val uri = route.uri.toUri()
    var level by rememberSaveable(route.uri) { mutableIntStateOf(route.level.coerceIn(1, 5)) }
    var replacement by rememberSaveable(route.uri) { mutableStateOf(route.replaceId.takeIf { it > 0 }) }
    var previewAvailable by rememberSaveable(route.uri) { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader("사진 등록", navigation = KkuNavigationIcon.Close, onNavigate = if (busy) null else onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Lg),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(KkuRadius.Card)).background(KkuColors.MutedSurface)) {
                AsyncImage(
                    model = uri, contentDescription = "등록할 사진", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    onSuccess = { previewAvailable = true }, onError = { previewAvailable = false },
                )
            }
            Text("레벨을 확인해 주세요", style = KkuText.Heading)
            Text("Lv $level · ${levelLabel(level)}", style = KkuText.CardTitle)
            if (route.replaceId == 0L) {
                KkuLevelSlider(level, {
                    if (level != it) replacement = null
                    level = it
                }, enabled = !busy)
            }
            val available = openSlot(photos, level, route.slot.takeIf { it > 0 && level == route.level })
            val candidates = photos.filter { it.level == level }.sortedBy(KkuLevelPhoto::slot)
            val matchingReplacement = candidates.firstOrNull { it.id == replacement }?.id
            if (available == null && route.replaceId == 0L) {
                Text("사진 3장이 모두 차 있어요. 바꿀 사진을 골라 주세요.", style = KkuText.BodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                    for (photo in candidates) {
                        Column(Modifier.weight(1f)) {
                            KkuPhotoSlot(images, photo, level, photo.slot, Modifier.fillMaxWidth()) {
                                if (!busy) replacement = photo.id
                            }
                            Text(if (replacement == photo.id) "교체 선택됨" else "${photo.slot}번", style = KkuText.Caption)
                        }
                    }
                }
            }
            error?.let { Text(it, style = KkuText.Caption, color = KkuColors.Error) }
            val replacing = route.replaceId != 0L || available == null
            val targetSlot = available.takeUnless { replacing }
            val targetPhoto = matchingReplacement.takeIf { replacing }
            KkuPrimaryButton(
                "저장",
                { onSave(uri, level, targetSlot, targetPhoto) },
                Modifier.fillMaxWidth(),
                enabled = previewAvailable && (targetSlot != null || targetPhoto != null),
                loading = busy,
            )
        }
    }
}
