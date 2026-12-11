package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GoldenYellow
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.theme.RoyalBlueDeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Decodes and compresses an image selected via Android's zero-permission Photo Picker
 * into a compact Base64 JPEG string suitable for Firestore sync.
 */
suspend fun compressImageUriToBase64(
    context: Context,
    uri: Uri,
    maxDimensionPx: Int = 256,
    jpegQuality: Int = 78,
    maxBase64Chars: Int = 120_000,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver

        // Pass 1: Read bounds only to avoid OOM on high-resolution camera photos
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null

        var sampleSize = 1
        while ((rawW / sampleSize) > maxDimensionPx * 2 || (rawH / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        // Pass 2: Decode downsampled bitmap
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        // Resize proportionally to maxDimensionPx
        val longestSide = max(decoded.width, decoded.height)
        val scaled = if (longestSide > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / longestSide.toFloat()
            val targetW = max(1, (decoded.width * scale).roundToInt())
            val targetH = max(1, (decoded.height * scale).roundToInt())
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        try {
            var quality = jpegQuality.coerceIn(35, 92)
            var currentBitmap = scaled
            while (quality >= 25) {
                val out = ByteArrayOutputStream()
                currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxBase64Chars) {
                    return@runCatching encoded
                }
                quality -= 12
            }
            // Final fallback: shrink bitmap 70% and compress at 45%
            val smaller = Bitmap.createScaledBitmap(
                currentBitmap,
                max(64, (currentBitmap.width * 0.7f).roundToInt()),
                max(64, (currentBitmap.height * 0.7f).roundToInt()),
                true,
            )
            val out = ByteArrayOutputStream()
            smaller.compress(Bitmap.CompressFormat.JPEG, 45, out)
            if (smaller != currentBitmap) smaller.recycle()
            val finalEncoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (finalEncoded.length <= maxBase64Chars) finalEncoded else null
        } finally {
            if (!scaled.isRecycled) scaled.recycle()
        }
    }.getOrNull()
}

fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

/**
 * Saves a received Base64 JPEG image to the device Gallery (API 29+ via MediaStore, zero permissions)
 * or app-specific Pictures directory on older Android versions.
 */
suspend fun saveBase64ImageToGallery(
    context: Context,
    base64: String,
    fileNamePrefix: String = "sunsshine_photo",
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32)
        val fileName = "${safePrefix}_${System.currentTimeMillis()}.jpg"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SunsshineAcademy")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create image file in Gallery.")
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Could not write image data.")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Pictures/SunsshineAcademy/$fileName"
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { it.write(bytes) }
            "Saved to ${file.name}"
        }
    }
}

@Composable
fun StudentAvatarView(
    dpBase64: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    borderColor: Color = GoldenYellow,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTagName: String? = null,
) {
    val bitmap = remember(dpBase64) { decodeBase64ToImageBitmap(dpBase64) }
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "S" }
    }

    val boxModifier = modifier
        .size(size)
        .let { if (testTagName != null) it.testTag(testTagName) else it }
        .let {
            if (onClick != null) {
                it.clickable(
                    role = Role.Button,
                    onClickLabel = if (showEditBadge) "Change profile photo" else "View profile photo of $name",
                    onClick = onClick,
                )
            } else {
                it
            }
        }

    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueBright)
                    )
                )
                .border(2.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$name profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.36f).coerceIn(12f, 28f).sp,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (showEditBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(GoldenYellow)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Update profile photo",
                    tint = RoyalBlueDeep,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
