package com.kkulevel.kkulevel.feature.mypage

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.session.SessionRepository
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import com.kkulevel.kkulevel.feature.screenError
import com.kkulevel.kkulevel.feature.screenRequest
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuTab
import java.io.IOException
import kotlinx.coroutines.launch

@Composable
internal fun PhotoRoutes(
    route: KkuRoute,
    user: SessionUser?,
    photos: PhotoRepository,
    account: SessionRepository,
    images: AuthenticatedImages,
    navigator: KkuNavigator,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val grouped by photos.photosByLevel.collectAsStateWithLifecycle()
    val visible = remember(grouped) {
        grouped.values.flatten().map { KkuLevelPhoto(it.id, it.level, it.slot, it.imageUrl, it.thumbUrl) }
    }
    var busy by remember(route) { mutableStateOf(false) }
    var error by remember(route) { mutableStateOf<String?>(null) }
    BackHandler(busy) {}

    suspend fun refresh() {
        error = null
        screenRequest({ photos.refresh() }) { error = screenError(it) }
    }

    fun mutate(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                screenRequest(action) { error = screenError(it) }
            } finally {
                busy = false
            }
        }
    }

    suspend fun readPhoto(uri: Uri): PhotoFile = try {
        PhotoFile(encodeKkuPhoto(context.contentResolver, uri))
    } catch (failure: IOException) {
        throw KkuApiException("PHOTO_INVALID_FILE", cause = failure)
    }

    fun deleteCameraFile(uri: Uri) {
        if (uri.authority == "${context.packageName}.files") context.contentResolver.delete(uri, null, null)
    }

    when (route) {
        KkuRoute.MyPage -> {
            // 마이페이지에서만 만들어서 사진 관리·등록 경로에서는 친구 코드를 받지 않아요
            val friendCodeViewModel: MyFriendCodeViewModel = hiltViewModel()
            LaunchedEffect(photos, user?.id) {
                friendCodeViewModel.load()
                refresh()
            }
            val friendCode by friendCodeViewModel.state.collectAsStateWithLifecycle()
            KkuMyPage(
                KkuMyPageState(
                    user?.nickname, user?.profileImagePath, visible.takeIf { grouped.isNotEmpty() },
                    photosError = if (busy) null else error, signingOut = busy,
                    friendCode = friendCode,
                ),
                images,
                onAddPhoto = { level, slot -> navigator.open(KkuRoute.PhotoSource(level, slot)) },
                onManagePhoto = { id -> navigator.open(KkuRoute.PhotoManage(id)) },
                onOpenSettings = { navigator.open(KkuRoute.Settings) },
                onOpenFriends = { navigator.selectTab(KkuTab.Friends) },
                onReassess = { navigator.open(KkuRoute.OnboardingRate(fromMyPage = true)) },
                onSignOut = { mutate { account.logout() } },
                onRetry = {
                    friendCodeViewModel.load()
                    scope.launch { refresh() }
                },
                onCopyFriendCode = { code ->
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("친구 코드", code)))
                        // Android 13부터는 시스템이 복사한 내용을 보여 줘서 앱은 따로 알리지 않아요
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) navigator.showMessage("친구 코드를 복사했어요")
                    }
                },
                onShareFriendCode = { code ->
                    if (!context.shareFriendCode(code)) {
                        scope.launch { navigator.showMessage("공유하지 못했어요. 코드를 복사해서 보내 주세요") }
                    }
                },
                modifier = modifier,
            )
        }
        is KkuRoute.PhotoManage -> KkuPhotoManage(
            photo = visible.firstOrNull { it.id == route.photoId },
            photos = visible,
            images = images,
            onReplace = { photo -> navigator.open(KkuRoute.PhotoSource(photo.level, photo.slot, photo.id)) },
            onMove = { id, level -> mutate { photos.move(id, level); navigator.back() } },
            onDelete = { id -> mutate { photos.delete(id); navigator.back() } },
            onClose = navigator::back,
            busy = busy,
            error = error,
        )
        is KkuRoute.PhotoSource -> KkuPhotoSource(
            onPicked = { uri ->
                if (route.replaceId > 0) {
                    mutate {
                        try {
                            photos.replaceFile(route.replaceId, readPhoto(uri))
                        } finally {
                            deleteCameraFile(uri)
                        }
                        navigator.back()
                    }
                } else {
                    navigator.open(KkuRoute.PhotoRegister(uri.toString(), route.level, route.slot, returnToResult = route.returnToResult))
                }
            },
            onClose = navigator::back,
            replacing = route.replaceId > 0,
            busy = busy,
            uploadError = error,
        )
        is KkuRoute.PhotoRegister -> {
            LaunchedEffect(photos, route) { if (grouped.isEmpty()) refresh() }
            val onClose = {
                deleteCameraFile(route.uri.toUri())
                navigator.back()
            }
            BackHandler(enabled = !busy, onBack = onClose)
            KkuPhotoRegistration(
                route, visible, images,
                onSave = { uri, level, slot, replaceId ->
                    mutate {
                        val jpeg = readPhoto(uri)
                        val saved = if (replaceId == null) photos.upload(level, jpeg, slot) else photos.replaceFile(replaceId, jpeg)
                        deleteCameraFile(uri)
                        navigator.finishPhotoRegistration(route, saved.level)
                    }
                },
                onClose = onClose,
                modifier = modifier,
                busy = busy,
                error = error,
            )
        }
        else -> error("Unexpected photo route: $route")
    }
}

/** OS 공유 시트로 친구 코드를 보내요. 시트를 열 앱이 없으면 false예요 */
private fun Context.shareFriendCode(code: String): Boolean {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "꾸레벨 친구 코드: $code")
    return try {
        startActivity(Intent.createChooser(send, "친구 코드 공유"))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
