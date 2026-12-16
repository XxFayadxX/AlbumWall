package com.fayad.albumwall

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Gets the album art of the playing song out of its media session. */
object ArtLoader {
    private val uriKeys = listOf(
        MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
        MediaMetadata.METADATA_KEY_ART_URI,
        MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
    )
    private val bitmapKeys = listOf(
        MediaMetadata.METADATA_KEY_ALBUM_ART,
        MediaMetadata.METADATA_KEY_ART,
        MediaMetadata.METADATA_KEY_DISPLAY_ICON,
    )

    fun hasArt(md: MediaMetadata): Boolean =
        bitmapKeys.any { md.getBitmap(it) != null } || uriKeys.any { !md.getString(it).isNullOrEmpty() }

    suspend fun load(ctx: Context, md: MediaMetadata): Bitmap? = withContext(Dispatchers.IO) {
        // A URI (when the player gives one) is usually larger than the embedded bitmap.
        for (k in uriKeys) {
            val s = md.getString(k)
            if (!s.isNullOrEmpty()) {
                val b = decodeUri(ctx, s)
                if (b != null) return@withContext b
            }
        }
        for (k in bitmapKeys) {
            val b = md.getBitmap(k)
            if (b != null) return@withContext soft(b)
        }
        null
    }

    private fun soft(b: Bitmap): Bitmap = b.copy(Bitmap.Config.ARGB_8888, false) ?: b

    private fun decodeUri(ctx: Context, raw: String): Bitmap? {
        return try {
            val s = if (raw.startsWith("spotify:image:")) {
                "https://i.scdn.co/image/" + raw.removePrefix("spotify:image:")
            } else raw
            val decoded: Bitmap? = when {
                s.startsWith("http://") || s.startsWith("https://") -> {
                    val c = URL(s).openConnection() as HttpURLConnection
                    try {
                        c.connectTimeout = 6000
                        c.readTimeout = 6000
                        c.inputStream.use { BitmapFactory.decodeStream(it) }
                    } finally {
                        c.disconnect()
                    }
                }
                s.startsWith("content://") ->
                    ctx.contentResolver.openInputStream(Uri.parse(s))?.use { BitmapFactory.decodeStream(it) }
                else -> null
            }
            if (decoded == null) null else soft(decoded)
        } catch (e: Exception) {
            null
        }
    }
}
