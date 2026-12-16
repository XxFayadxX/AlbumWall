package com.fayad.albumwall

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Small settings store. Values are Compose state, so the UI updates by itself. */
object Prefs {
    private var sp: SharedPreferences? = null

    var autoChange by mutableStateOf(true)
        private set
    var target by mutableStateOf(Target.BOTH)
        private set
    var style by mutableStateOf(WallStyle.BLUR)
        private set

    /** -1 = never, 0 = as soon as music stops, otherwise minutes. */
    var restoreMinutes by mutableStateOf(5)
        private set
    var sources by mutableStateOf(setOf("com.spotify.music"))
        private set
    var translateTo by mutableStateOf("en")
        private set
    var showTranslation by mutableStateOf(true)
        private set

    @Synchronized
    fun init(ctx: Context) {
        if (sp != null) return
        val p = ctx.applicationContext.getSharedPreferences("albumwall", Context.MODE_PRIVATE)
        sp = p
        autoChange = p.getBoolean("auto", true)
        target = runCatching { Target.valueOf(p.getString("target", "BOTH") ?: "BOTH") }.getOrDefault(Target.BOTH)
        style = runCatching { WallStyle.valueOf(p.getString("style", "BLUR") ?: "BLUR") }.getOrDefault(WallStyle.BLUR)
        restoreMinutes = p.getInt("restore", 5)
        val saved = p.getStringSet("sources", null)
        sources = saved?.toSet() ?: setOf("com.spotify.music")
        translateTo = p.getString("lang", null) ?: defaultLang()
        showTranslation = p.getBoolean("showTr", true)
    }

    private fun defaultLang(): String {
        val l = Locale.getDefault().language
        return when {
            l == "zh" -> "zh-CN"
            l in LANG_CODES -> l
            else -> "en"
        }
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val e = sp?.edit() ?: return
        e.block()
        e.apply()
    }

    fun changeAuto(v: Boolean) { autoChange = v; edit { putBoolean("auto", v) } }
    fun changeTarget(v: Target) { target = v; edit { putString("target", v.name) } }
    fun changeStyle(v: WallStyle) { style = v; edit { putString("style", v.name) } }
    fun changeRestore(v: Int) { restoreMinutes = v; edit { putInt("restore", v) } }
    fun changeLang(v: String) { translateTo = v; edit { putString("lang", v) } }
    fun changeShowTranslation(v: Boolean) { showTranslation = v; edit { putBoolean("showTr", v) } }

    fun toggleSource(pkg: String, on: Boolean) {
        val next = if (on) sources + pkg else sources - pkg
        sources = next
        edit { putStringSet("sources", next.toSet()) }
    }
}
