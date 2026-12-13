package com.kkulevel.kkulevel.core.designsystem.image

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.SubcomposeAsyncImage
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.kkulevel.kkulevel.core.network.KkuNetwork
import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.core.designsystem.KkuInfoPill
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath

class AuthenticatedImages(
    context: Context,
    private val network: KkuNetwork,
    sessions: SessionStore,
    scope: CoroutineScope,
) {
    internal val session = sessions.state
    internal val loader = ImageLoader.Builder(context.applicationContext)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { network.http })) }
        .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("authenticated_images").toOkioPath()).build() }
        .build()

    init {
        scope.launch {
            session.map { it?.identity }.distinctUntilChanged().collect { clear() }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
    }

    internal fun resolve(path: String): String? {
        val base = network.baseUrl
        val url = base.resolve(path) ?: return null
        return url.takeIf { it.host == base.host && it.scheme == base.scheme && it.port == base.port }?.toString()
    }
}

@Composable
fun KkuAuthenticatedPhoto(
    images: AuthenticatedImages,
    path: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    scale: ContentScale = ContentScale.Crop,
    onLoadError: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val session by images.session.collectAsState()
    val identity = session?.identity
    val request = remember(context, images, path, identity) {
        if (path.isNullOrBlank() || identity == null) {
            null
        } else {
            images.resolve(path)?.let { url ->
                val scopedKey = "$identity:$url"
                ImageRequest.Builder(context)
                    .data(url)
                    .memoryCacheKey(scopedKey)
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build()
            }
        }
    }
    Box(modifier.background(KkuColors.MutedSurface), contentAlignment = Alignment.Center) {
        if (request == null) {
            KkuPhotoPlaceholder()
        } else {
            SubcomposeAsyncImage(
                model = request,
                imageLoader = images.loader,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = scale,
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                },
                onError = { onLoadError?.invoke() },
                error = {
                    val failedPainter = painter
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (maxWidth < 120.dp) {
                            KkuPhotoPlaceholder()
                        } else {
                            TextButton(onClick = { failedPainter.restart() }) {
                                Text("사진 다시 불러오기", style = KkuText.Label, color = KkuColors.Text)
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
fun KkuOutfitImage(
    images: AuthenticatedImages,
    path: String?,
    modifier: Modifier = Modifier,
    level: Int? = null,
    referenceOutfit: Boolean = false,
    contentDescription: String? = null,
) {
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(KkuRadius.Card))) {
        KkuAuthenticatedPhoto(images, path, contentDescription, Modifier.matchParentSize())
        if (level != null || referenceOutfit) {
            val label = listOfNotNull(level?.let { "Lv $it" }, "기준 착장".takeIf { referenceOutfit }).joinToString(" · ")
            KkuInfoPill(label, Modifier.align(Alignment.TopStart).padding(KkuSpacing.Md))
        }
    }
}

@Composable
private fun KkuPhotoPlaceholder() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("사진 없음", style = KkuText.Caption, color = KkuColors.MutedText)
    }
}
