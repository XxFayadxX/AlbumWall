package com.fayad.albumwall

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

fun hasListenerAccess(ctx: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlbumWallTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val ok = hasListenerAccess(this)
        NowPlaying.access.value = ok
        if (ok && !NowPlaying.listenerConnected.value) {
            try {
                NotificationListenerService.requestRebind(ComponentName(this, MusicListenerService::class.java))
            } catch (e: Exception) {
            }
        }
    }
}

@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(0) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { IOSTabBar(tab) { tab = it } },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> NowPlayingScreen()
                1 -> LyricsScreen()
                2 -> HistoryScreen()
                else -> SettingsScreen()
            }
        }
    }
}

@Composable
fun IOSTabBar(selected: Int, onSelect: (Int) -> Unit) {
    val items: List<Pair<ImageVector, Int>> = listOf(
        Icons.Filled.MusicNote to R.string.tab_now,
        Icons.Filled.Translate to R.string.tab_lyrics,
        Icons.Filled.History to R.string.tab_history,
        Icons.Filled.Settings to R.string.tab_settings,
    )
    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Column {
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(56.dp),
            ) {
                items.forEachIndexed { i, (icon, label) ->
                    val tint = if (i == selected) MaterialTheme.colorScheme.primary else Color(0xFF8E8E93)
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelect(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                        Text(stringResource(label), fontSize = 10.sp, color = tint)
                    }
                }
            }
        }
    }
}
