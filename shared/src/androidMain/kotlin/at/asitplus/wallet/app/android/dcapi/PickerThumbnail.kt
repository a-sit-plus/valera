package at.asitplus.wallet.app.android.dcapi

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Longest side of the picture shown next to a credential in the Credential Manager picker, in pixels. */
private const val PICKER_THUMBNAIL_SIZE = 192

private const val PICKER_THUMBNAIL_JPEG_QUALITY = 85

/**
 * Scales a credential's picture, e.g. a portrait, down to a thumbnail for the Credential Manager picker, which only
 * shows it as a small icon. Full-size pictures of several credentials exceed the Binder transaction limit of the
 * registration.
 *
 * @return the thumbnail, the picture itself if it is not larger, or `null` if it can not be decoded, in which case the
 * picker could not show it either
 */
internal fun ByteArray.toPickerThumbnail(): ByteArray? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(this, 0, size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    // Decode a power-of-two subsample that is still at least as large as the thumbnail
    var sampleSize = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= PICKER_THUMBNAIL_SIZE) {
        sampleSize *= 2
    }
    val sampled = BitmapFactory.decodeByteArray(
        this, 0, size, BitmapFactory.Options().apply { inSampleSize = sampleSize }
    ) ?: return null

    val scale = PICKER_THUMBNAIL_SIZE.toFloat() / max(sampled.width, sampled.height)
    val thumbnail = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            sampled,
            (sampled.width * scale).roundToInt().coerceAtLeast(1),
            (sampled.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    } else {
        sampled
    }
    val encoded = ByteArrayOutputStream().use { stream ->
        if (thumbnail.hasAlpha()) {
            thumbnail.compress(Bitmap.CompressFormat.PNG, 100, stream)
        } else {
            thumbnail.compress(Bitmap.CompressFormat.JPEG, PICKER_THUMBNAIL_JPEG_QUALITY, stream)
        }
        stream.toByteArray()
    }
    return if (encoded.size < size) encoded else this
}
