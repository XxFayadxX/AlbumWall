package com.fayad.albumwall

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object WallpaperEngine {

    fun screenSize(ctx: Context): Pair<Int, Int> {
        val b = ctx.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        return min(b.width(), b.height()) to max(b.width(), b.height())
    }

    fun setWallpaper(ctx: Context, bmp: Bitmap, target: Target) {
        val wm = WallpaperManager.getInstance(ctx)
        val flags = when (target) {
            Target.HOME -> WallpaperManager.FLAG_SYSTEM
            Target.LOCK -> WallpaperManager.FLAG_LOCK
            Target.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        wm.setBitmap(bmp, null, true, flags)
    }

    /** Renders the current style for the song, sets it, and keeps a copy in History. */
    fun applyTrack(ctx: Context, art: Bitmap, title: String, artist: String): Boolean {
        return try {
            val (w, h) = screenSize(ctx)
            val bmp = WallpaperRenderer.render(art, Prefs.style, w, h, title, artist)
            setWallpaper(ctx, bmp, Prefs.target)
            History.save(ctx, bmp)
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun restoreFile(ctx: Context): File = File(ctx.filesDir, "default_wallpaper.jpg")

    fun restore(ctx: Context): Boolean {
        return try {
            val f = restoreFile(ctx)
            if (!f.exists()) return false
            val img = BitmapFactory.decodeFile(f.path) ?: return false
            val (w, h) = screenSize(ctx)
            val bmp = WallpaperRenderer.render(img, WallStyle.COVER, w, h, "", "")
            setWallpaper(ctx, bmp, Prefs.target)
            true
        } catch (e: Throwable) {
            false
        }
    }

    /** Saves an image the user picked as the "restore" wallpaper. */
    fun saveRestoreImage(ctx: Context, uri: Uri): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false
            FileOutputStream(restoreFile(ctx)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            true
        } catch (e: Throwable) {
            false
        }
    }
}

object History {
    fun dir(ctx: Context): File = File(ctx.filesDir, "history").apply { mkdirs() }

    fun list(ctx: Context): List<File> =
        dir(ctx).listFiles()?.filter { it.extension == "jpg" }?.sortedByDescending { it.name } ?: emptyList()

    fun save(ctx: Context, bmp: Bitmap) {
        val f = File(dir(ctx), "${System.currentTimeMillis()}.jpg")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        list(ctx).drop(40).forEach { it.delete() }
        NowPlaying.historyVersion.value = NowPlaying.historyVersion.value + 1
    }

    fun delete(ctx: Context, f: File) {
        f.delete()
        NowPlaying.historyVersion.value = NowPlaying.historyVersion.value + 1
    }

    fun saveToGallery(ctx: Context, f: File): Boolean {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "AlbumWall_${System.currentTimeMillis()}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AlbumWall")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun share(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
