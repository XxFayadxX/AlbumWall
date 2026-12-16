package com.fayad.albumwall

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Notification access gives us the active media sessions (Spotify and friends),
 * which carry the title, artist and album art of the song that is playing.
 */
class MusicListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val controllers = HashMap<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var msm: MediaSessionManager? = null

    private var lastKey = ""
    private var appliedKey = ""
    private var loadJob: Job? = null
    private var applyJob: Job? = null
    private var restoreJob: Job? = null

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> bind(list ?: emptyList()) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Prefs.init(applicationContext)
        NowPlaying.listenerConnected.value = true
        NowPlaying.access.value = true
        val m = getSystemService(MediaSessionManager::class.java)
        msm = m
        val cn = ComponentName(this, MusicListenerService::class.java)
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, cn)
            bind(m.getActiveSessions(cn))
        } catch (e: SecurityException) {
            // access was revoked while connecting
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NowPlaying.listenerConnected.value = false
        cleanup()
    }

    override fun onDestroy() {
        cleanup()
        scope.cancel()
        super.onDestroy()
    }

    private fun cleanup() {
        try {
            msm?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (e: Exception) {
        }
        for ((c, cb) in controllers.values) c.unregisterCallback(cb)
        controllers.clear()
    }

    private fun bind(list: List<MediaController>) {
        val tokens = list.map { it.sessionToken }.toSet()
        for (token in controllers.keys.toList()) {
            if (token !in tokens) {
                controllers.remove(token)?.let { (c, cb) -> c.unregisterCallback(cb) }
            }
        }
        for (c in list) {
            val token = c.sessionToken
            if (controllers.containsKey(token)) continue
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
                override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                override fun onSessionDestroyed() = refresh()
            }
            c.registerCallback(cb, mainHandler)
            controllers[token] = c to cb
        }
        refresh()
    }

    private fun isPlaying(c: MediaController): Boolean = c.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun refresh() {
        val allowed = Prefs.sources
        val cands = controllers.values.map { it.first }
            .filter { allowed.isEmpty() || allowed.contains(it.packageName) }
        val ctrl = cands.firstOrNull { isPlaying(it) } ?: cands.firstOrNull { it.metadata != null }
        val md = ctrl?.metadata
        if (ctrl == null || md == null) {
            markStopped()
            return
        }

        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val album = md.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val duration = md.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val pkg = ctrl.packageName ?: ""
        val playing = isPlaying(ctrl)
        val key = "$pkg|$title|$artist|$album"

        val cur = NowPlaying.track.value
        if (key == lastKey && cur != null && (cur.art != null || !ArtLoader.hasArt(md))) {
            val updated = if (cur.isPlaying != playing) {
                cur.copy(isPlaying = playing).also { NowPlaying.track.value = it }
            } else cur
            onPlayState(updated)
            return
        }

        lastKey = key
        loadJob?.cancel()
        loadJob = scope.launch {
            val art = ArtLoader.load(applicationContext, md)
            val t = Track(title, artist, album, duration, pkg, art, isPlaying(ctrl))
            NowPlaying.track.value = t
            withContext(Dispatchers.Main) { onPlayState(t) }
        }
    }

    private fun markStopped() {
        val cur = NowPlaying.track.value
        if (cur != null && cur.isPlaying) NowPlaying.track.value = cur.copy(isPlaying = false)
        scheduleRestore()
    }

    private fun onPlayState(t: Track) {
        if (t.isPlaying) {
            restoreJob?.cancel()
            restoreJob = null
            maybeApply(t)
        } else {
            scheduleRestore()
        }
    }

    private fun maybeApply(t: Track) {
        if (!Prefs.autoChange || !t.isPlaying) return
        val art = t.art ?: return
        if (t.title.equals("Advertisement", ignoreCase = true)) return
        if (t.key == appliedKey) return
        appliedKey = t.key
        applyJob?.cancel()
        applyJob = scope.launch {
            WallpaperEngine.applyTrack(applicationContext, art, t.title, t.artist)
        }
    }

    private fun scheduleRestore() {
        if (restoreJob?.isActive == true) return
        val mins = Prefs.restoreMinutes
        if (mins < 0 || appliedKey.isEmpty()) return
        restoreJob = scope.launch {
            delay(mins * 60_000L)
            WallpaperEngine.restore(applicationContext)
            appliedKey = ""
        }
    }
}
