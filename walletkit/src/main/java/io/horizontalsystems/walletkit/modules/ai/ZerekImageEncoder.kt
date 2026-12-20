package io.horizontalsystems.walletkit.modules.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_IMAGE_EDGE_PX = 1024
private const val JPEG_QUALITY = 78
private const val MAX_ENCODED_BYTES = 1_500_000

internal data class AttachedImage(
    val dataUrl: String,
    val preview: ImageBitmap,
    val sizeKb: Int,
)

internal suspend fun encodeImageUri(context: Context, uri: Uri): AttachedImage? = withContext(Dispatchers.IO) {
    try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            val height = info.size.height
            val longest = max(width, height)
            if (longest > MAX_IMAGE_EDGE_PX) {
                val scale = MAX_IMAGE_EDGE_PX.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        val jpegBytes = output.toByteArray()
        if (jpegBytes.isEmpty() || jpegBytes.size > MAX_ENCODED_BYTES) {
            return@withContext null
        }
        val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        AttachedImage(
            dataUrl = "data:image/jpeg;base64,$base64",
            preview = bitmap.asImageBitmap(),
            sizeKb = (jpegBytes.size / 1024).coerceAtLeast(1),
        )
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
