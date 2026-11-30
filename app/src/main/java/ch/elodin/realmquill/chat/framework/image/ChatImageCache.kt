package ch.elodin.realmquill.chat.framework.image

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Images of the DM (maps up to 8 MB). Decoded at most [MAX_EDGE_PX] wide, so that a big map does not
 * fill the memory; the last images stay in memory for scrolling.
 */
class ChatImageCache(private val source: suspend (String) -> ByteArray?) {

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * BYTES_PER_PIXEL
    }

    suspend fun load(key: String): ImageBitmap? {
        cache.get(key)?.let { return it }
        val bytes = source(key) ?: return null
        val image = withContext(Dispatchers.Default) { decode(bytes) } ?: return null
        cache.put(key, image)
        return image
    }

    private fun decode(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_EDGE_PX) sampleSize *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }

    private companion object {
        const val MAX_EDGE_PX = 2048
        const val BYTES_PER_PIXEL = 4
        const val MAX_CACHE_BYTES = 48 * 1024 * 1024
    }
}
