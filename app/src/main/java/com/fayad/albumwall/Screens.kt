package com.fayad.albumwall

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ======================= Now Playing =======================

@Composable
private fun styleLabel(s: WallStyle): String = stringResource(
    when (s) {
        WallStyle.BLUR -> R.string.style_blur
        WallStyle.COVER -> R.string.style_cover
        WallStyle.CD -> R.string.style_cd
        WallStyle.SQUARE -> R.string.style_square
        WallStyle.CARD -> R.string.style_card
        WallStyle.GLASS -> R.string.style_glass
    }
)

@Composable
fun NowPlayingScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val track by NowPlaying.track.collectAsState()
    val access by NowPlaying.access.collectAsState()
    val t = track
    val art = t?.art ?: DemoArt.bitmap
    val sampleTitle = stringResource(R.string.sample_title)
    val sampleArtist = stringResource(R.string.sample_artist)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        LargeTitle(stringResource(R.string.tab_now))
        if (!access) {
            AccessCard()
            Spacer(Modifier.height(16.dp))
        }
        TrackHero(t)

        SectionHeader(stringResource(R.string.style_title))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(WallStyle.values().toList()) { s ->
                StyleThumb(
                    style = s,
                    art = art,
                    title = t?.title ?: sampleTitle,
                    artist = t?.artist ?: sampleArtist,
                    selected = Prefs.style == s,
                    onClick = { Prefs.changeStyle(s) },
                )
            }
        }

        SectionHeader(stringResource(R.string.apply_to))
        Segmented(
            options = listOf(
                stringResource(R.string.target_home),
                stringResource(R.string.target_lock),
                stringResource(R.string.target_both),
            ),
            selected = Prefs.target.ordinal,
            onSelect = { Prefs.changeTarget(Target.values()[it]) },
        )

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                val cur = track
                val a = cur?.art
                if (cur == null || a == null) {
                    Toast.makeText(ctx, ctx.getString(R.string.no_art), Toast.LENGTH_SHORT).show()
                } else {
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) {
                            WallpaperEngine.applyTrack(ctx.applicationContext, a, cur.title, cur.artist)
                        }
                        val msg = if (ok) R.string.applied else R.string.apply_failed
                        Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_SHORT).show()
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.apply_now), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(20.dp))
        Group {
            SettingRow(stringResource(R.string.auto_change)) {
                IOSSwitch(Prefs.autoChange) { Prefs.changeAuto(it) }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun TrackHero(t: Track?) {
    val art = t?.art
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .padding(top = 4.dp, bottom = 4.dp)
                .size(268.dp)
                .shadow(22.dp, RoundedCornerShape(22.dp), clip = false),
            contentAlignment = Alignment.Center,
        ) {
            ArtImage(art, Modifier.fillMaxSize(), 22)
            if (art == null) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(72.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            t?.title ?: stringResource(R.string.nothing_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
        )
        val sub = t?.artist?.takeIf { it.isNotBlank() } ?: if (t == null) stringResource(R.string.nothing_sub) else ""
        if (sub.isNotEmpty()) {
            Text(
                sub,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (t != null) {
            Text(
                stringResource(if (t.isPlaying) R.string.playing_on else R.string.paused_on, appLabel(t.pkg)),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun AccessCard() {
    val ctx = LocalContext.current
    Group {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.access_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                stringResource(R.string.access_body),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Button(
                onClick = {
                    ctx.startActivity(
                        Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                Text(stringResource(R.string.open_settings))
            }
        }
    }
}

@Composable
private fun StyleThumb(
    style: WallStyle,
    art: Bitmap,
    title: String,
    artist: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val preview by produceState<Bitmap?>(null, art, style, title, artist) {
        value = withContext(Dispatchers.Default) {
            WallpaperRenderer.render(art, style, 216, 468, title, artist)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .width(104.dp)
                .aspectRatio(216f / 468f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier),
        ) {
            preview?.let {
                Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Text(
            styleLabel(style),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

// ======================= Lyrics + translation =======================

private data class LyricsUi(
    val loading: Boolean = false,
    val notFound: Boolean = false,
    val lines: List<LyricLine> = emptyList(),
    val translating: Boolean = false,
    val failed: Boolean = false,
)

@Composable
fun LyricsScreen() {
    val track by NowPlaying.track.collectAsState()
    val t = track
    var ui by remember { mutableStateOf(LyricsUi()) }
    val lang = Prefs.translateTo
    val showTr = Prefs.showTranslation

    LaunchedEffect(t?.title, t?.artist, lang, showTr) {
        if (t == null) {
            ui = LyricsUi()
            return@LaunchedEffect
        }
        ui = LyricsUi(loading = true)
        val text = LyricsRepo.lyrics(t)
        if (text == null) {
            ui = LyricsUi(notFound = true)
            return@LaunchedEffect
        }
        val orig = text.lines().map { it.trim() }
        ui = LyricsUi(lines = orig.map { LyricLine(it, null) }, translating = showTr)
        if (showTr) {
            val tr = LyricsRepo.translate(orig, lang)
            val allFailed = orig.indices.none { orig[it].isNotBlank() && tr.getOrNull(it) != null }
            ui = LyricsUi(
                lines = orig.mapIndexed { i, s -> LyricLine(s, tr.getOrNull(i)) },
                failed = allFailed,
            )
        }
    }

    val gray = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item { LargeTitle(stringResource(R.string.tab_lyrics)) }
        if (t != null) {
            item {
                Text(
                    t.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(t.artist, fontSize = 15.sp, color = gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(14.dp))
                Group {
                    SettingRow(stringResource(R.string.show_translation)) {
                        IOSSwitch(showTr) { Prefs.changeShowTranslation(it) }
                    }
                    RowDivider()
                    PickerRow(
                        stringResource(R.string.translate_to),
                        langName(lang),
                        LANG_CODES.map { it to langName(it) },
                    ) { Prefs.changeLang(it) }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        item {
            val msg = when {
                t == null -> stringResource(R.string.lyrics_idle)
                ui.loading -> stringResource(R.string.lyrics_loading)
                ui.notFound -> stringResource(R.string.lyrics_none)
                ui.translating -> stringResource(R.string.translating)
                ui.failed -> stringResource(R.string.translate_failed)
                else -> ""
            }
            if (msg.isNotEmpty()) {
                Text(msg, fontSize = 15.sp, color = gray, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
        items(ui.lines) { l ->
            if (l.original.isBlank()) {
                Spacer(Modifier.height(14.dp))
            } else {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(
                        l.original,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    val tr = l.translated
                    if (!tr.isNullOrBlank() && showTr) {
                        Text(tr, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ======================= History =======================

@Composable
private fun HistoryThumb(f: File, onClick: () -> Unit) {
    val bmp by produceState<Bitmap?>(null, f) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 4 })
        }
    }
    Box(
        Modifier
            .aspectRatio(9f / 19.5f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() },
    ) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version by NowPlaying.historyVersion.collectAsState()
    var files by remember { mutableStateOf(emptyList<File>()) }
    var selected by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(version) {
        files = withContext(Dispatchers.IO) { History.list(ctx) }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { LargeTitle(stringResource(R.string.tab_history)) }
        if (files.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.history_empty),
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        gridItems(files, key = { it.name }) { f -> HistoryThumb(f) { selected = f } }
    }

    val current = selected
    if (current != null) {
        ModalBottomSheet(onDismissRequest = { selected = null }) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                Group {
                    SettingRow(stringResource(R.string.action_set), onClick = {
                        selected = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                try {
                                    val bmp = BitmapFactory.decodeFile(current.path)
                                    WallpaperEngine.setWallpaper(ctx.applicationContext, bmp, Prefs.target)
                                    true
                                } catch (e: Throwable) {
                                    false
                                }
                            }
                            val msg = if (ok) R.string.applied else R.string.apply_failed
                            Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_SHORT).show()
                        }
                    })
                    RowDivider()
                    SettingRow(stringResource(R.string.action_save), onClick = {
                        selected = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { History.saveToGallery(ctx, current) }
                            val msg = if (ok) R.string.saved else R.string.apply_failed
                            Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_SHORT).show()
                        }
                    })
                    RowDivider()
                    SettingRow(stringResource(R.string.action_share), onClick = {
                        selected = null
                        History.share(ctx, current)
                    })
                    RowDivider()
                    SettingRow(stringResource(R.string.action_delete), onClick = {
                        selected = null
                        History.delete(ctx, current)
                    })
                }
            }
        }
    }
}

// ======================= Settings =======================

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val access by NowPlaying.access.collectAsState()
    var hasRestore by remember { mutableStateOf(WallpaperEngine.restoreFile(ctx).exists()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { WallpaperEngine.saveRestoreImage(ctx.applicationContext, uri) }
                if (ok) hasRestore = true
            }
        }
    }

    val restoreValues = listOf(0, 1, 5, 15, 30, -1)
    fun restoreLabel(m: Int): String = when {
        m < 0 -> ctx.getString(R.string.restore_never)
        m == 0 -> ctx.getString(R.string.restore_now)
        else -> ctx.getString(R.string.restore_min, m)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        LargeTitle(stringResource(R.string.tab_settings))

        SectionHeader(stringResource(R.string.settings_wallpaper))
        Group {
            SettingRow(stringResource(R.string.auto_change)) {
                IOSSwitch(Prefs.autoChange) { Prefs.changeAuto(it) }
            }
            RowDivider()
            PickerRow(
                stringResource(R.string.restore_title),
                restoreLabel(Prefs.restoreMinutes),
                restoreValues.map { it.toString() to restoreLabel(it) },
            ) { Prefs.changeRestore(it.toInt()) }
            RowDivider()
            SettingRow(stringResource(R.string.restore_image), onClick = { picker.launch("image/*") }) {
                Text(
                    stringResource(if (hasRestore) R.string.restore_image_set else R.string.restore_image_none),
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SectionFooter(stringResource(R.string.restore_footer))

        SectionHeader(stringResource(R.string.music_apps))
        Group {
            MUSIC_APPS.forEachIndexed { i, (pkg, name) ->
                if (i > 0) RowDivider()
                SettingRow(name) {
                    IOSSwitch(Prefs.sources.contains(pkg)) { Prefs.toggleSource(pkg, it) }
                }
            }
        }
        SectionFooter(stringResource(R.string.music_apps_footer))

        SectionHeader(stringResource(R.string.translation_section))
        Group {
            PickerRow(
                stringResource(R.string.translate_to),
                langName(Prefs.translateTo),
                LANG_CODES.map { it to langName(it) },
            ) { Prefs.changeLang(it) }
            RowDivider()
            SettingRow(stringResource(R.string.show_translation)) {
                IOSSwitch(Prefs.showTranslation) { Prefs.changeShowTranslation(it) }
            }
        }

        Spacer(Modifier.height(20.dp))
        Group {
            SettingRow(
                stringResource(R.string.access_row),
                onClick = {
                    ctx.startActivity(
                        Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (access) R.string.on else R.string.off),
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            RowDivider()
            SettingRow(stringResource(R.string.version)) {
                Text("1.0", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}
