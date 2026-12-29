package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EvangelismRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

object ProfilePhotoHelper {

    private const val TARGET_AVATAR_PX = 160

    suspend fun encodeUriToThumbnailBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeScaledBitmap(context, uri, TARGET_AVATAR_PX)
                    ?: error("No se pudo leer la imagen seleccionada.")
                val cropped = centerCropSquare(decoded, TARGET_AVATAR_PX)
                if (cropped !== decoded) {
                    decoded.recycle()
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    cropped.compress(Bitmap.CompressFormat.JPEG, 76, out)
                    val firstPass = out.toByteArray()
                    if (firstPass.size <= 68_000) {
                        firstPass
                    } else {
                        out.reset()
                        cropped.compress(Bitmap.CompressFormat.JPEG, 52, out)
                        out.toByteArray()
                    }
                }
                cropped.recycle()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                require(encoded.length <= EvangelismRepository.MAX_PHOTO_BASE64_LENGTH) {
                    "La imagen sigue siendo muy pesada; elige otra foto más ligera."
                }
                encoded
            }
        }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width.coerceAtLeast(1)
                val height = info.size.height.coerceAtLeast(1)
                val minSide = min(width, height).toFloat()
                if (minSide > maxDim) {
                    val scale = maxDim / minSide
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val minSide = min(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (minSide / (sampleSize * 2) >= maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }

    private fun centerCropSquare(source: Bitmap, targetSize: Int): Bitmap {
        val side = min(source.width, source.height).coerceAtLeast(1)
        val xOffset = ((source.width - side) / 2).coerceAtLeast(0)
        val yOffset = ((source.height - side) / 2).coerceAtLeast(0)
        val square = Bitmap.createBitmap(source, xOffset, yOffset, side, side)
        if (side == targetSize) return square
        val scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
        if (scaled !== square) {
            square.recycle()
        }
        return scaled
    }

    fun decodeBase64ToBitmap(photoBase64: String?): Bitmap? {
        val clean = photoBase64?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private val avatarCache = LruCache<String, ImageBitmap>(24)

    fun getCachedAvatar(photoBase64: String?): ImageBitmap? {
        val clean = photoBase64?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return avatarCache.get("${clean.length}_${clean.hashCode()}")
    }

    fun decodeBase64ToImageBitmapCached(photoBase64: String?): ImageBitmap? {
        val clean = photoBase64?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val key = "${clean.length}_${clean.hashCode()}"
        avatarCache.get(key)?.let { return it }
        return decodeBase64ToBitmap(clean)?.asImageBitmap()?.also { bitmap ->
            avatarCache.put(key, bitmap)
        }
    }

    fun initialsForName(name: String): String {
        val parts = name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> ""
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts[1].first()}".uppercase()
        }
    }
}

@Composable
fun MemberAvatar(
    name: String,
    photoBase64: String?,
    accentColor: Color,
    containerColor: Color,
    size: Dp = 54.dp,
    showCameraBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cachedBitmap = remember(photoBase64) {
        ProfilePhotoHelper.getCachedAvatar(photoBase64)
    }
    val bitmap by produceState(initialValue = cachedBitmap, photoBase64) {
        if (value == null && !photoBase64.isNullOrBlank()) {
            value = withContext(Dispatchers.IO) {
                ProfilePhotoHelper.decodeBase64ToImageBitmapCached(photoBase64)
            }
        }
    }
    val initials = remember(name) { ProfilePhotoHelper.initialsForName(name) }

    val avatarContent: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(containerColor, CircleShape)
                    .border(BorderStroke(1.5.dp, accentColor.copy(alpha = 0.75f)), CircleShape)
            ) {
                val resolvedBitmap = bitmap
                if (resolvedBitmap != null) {
                    Image(
                        bitmap = resolvedBitmap,
                        contentDescription = "Foto de $name",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (initials.isNotEmpty()) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = (size.value * 0.34f).sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Foto de $name",
                        tint = accentColor,
                        modifier = Modifier.size(size * 0.5f)
                    )
                }
            }

            if (showCameraBadge) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = "Cambiar foto",
                            modifier = Modifier
                                .padding(3.dp)
                                .size(12.dp)
                        )
                    }
                }
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = Color.Transparent,
            shape = CircleShape,
            modifier = modifier
                .minimumInteractiveComponentSize()
        ) {
            avatarContent()
        }
    } else {
        Box(modifier = modifier) {
            avatarContent()
        }
    }
}
