package com.fayad.albumwall

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow

enum class WallStyle { BLUR, COVER, CD, SQUARE, CARD, GLASS }

enum class Target { HOME, LOCK, BOTH }

data class Track(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val pkg: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
) {
    val key: String get() = "$pkg|$title|$artist|$album"
}

/** Shared live state between the listener service and the UI. */
object NowPlaying {
    val track = MutableStateFlow<Track?>(null)
    val listenerConnected = MutableStateFlow(false)
    val access = MutableStateFlow(false)
    val historyVersion = MutableStateFlow(0)
}

val MUSIC_APPS: List<Pair<String, String>> = listOf(
    "com.spotify.music" to "Spotify",
    "com.google.android.apps.youtube.music" to "YouTube Music",
    "com.apple.android.music" to "Apple Music",
    "com.anghami" to "Anghami",
    "deezer.android.app" to "Deezer",
    "com.amazon.mp3" to "Amazon Music",
    "com.soundcloud.android" to "SoundCloud",
    "com.aspiro.tidal" to "TIDAL",
)

fun appLabel(pkg: String): String = MUSIC_APPS.firstOrNull { it.first == pkg }?.second ?: pkg

/** Codes understood by the translation endpoint. */
val LANG_CODES: List<String> = listOf(
    "ar", "en", "fr", "es", "de", "tr", "ru", "hi", "ko", "ja", "zh-CN", "pt", "it", "id", "fa", "ur",
)
