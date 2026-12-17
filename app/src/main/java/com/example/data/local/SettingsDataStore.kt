package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pixoraSettingsStore by preferencesDataStore(name = "pixora_settings")

data class StudioSettings(
    val themeMode: String = "system",          // light, dark, system
    val accentKey: String = "cobalt",
    val editorBackdropKey: String = "charcoal",
    val fontKey: String = "studio",
    val compactToolbar: Boolean = false,
    val toolbarOrder: String = "adjust,filter,layers,text,draw,shape,ai,select,fx,animate",
    val defaultExportQuality: Int = 92,
    val defaultCanvasWidth: Int = 1080,
    val defaultCanvasHeight: Int = 1080,
    val autoSave: Boolean = true,
    val showGrid: Boolean = false,
    val showRulers: Boolean = false,
    val snapToGuides: Boolean = true
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_key")
        val BACKDROP = stringPreferencesKey("editor_backdrop")
        val FONT = stringPreferencesKey("font_key")
        val COMPACT = booleanPreferencesKey("compact_toolbar")
        val QUALITY = intPreferencesKey("export_quality")
        val WIDTH = intPreferencesKey("default_width")
        val HEIGHT = intPreferencesKey("default_height")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val GRID = booleanPreferencesKey("show_grid")
        val RULERS = booleanPreferencesKey("show_rulers")
        val SNAP = booleanPreferencesKey("snap_guides")
        val SEEDED = booleanPreferencesKey("seeded_v1")
    }

    val settingsFlow: Flow<StudioSettings> = context.pixoraSettingsStore.data.map { p ->
        StudioSettings(
            themeMode = p[Keys.THEME_MODE] ?: "system",
            accentKey = p[Keys.ACCENT] ?: "cobalt",
            editorBackdropKey = p[Keys.BACKDROP] ?: "charcoal",
            fontKey = p[Keys.FONT] ?: "studio",
            compactToolbar = p[Keys.COMPACT] ?: false,
            defaultExportQuality = p[Keys.QUALITY] ?: 92,
            defaultCanvasWidth = p[Keys.WIDTH] ?: 1080,
            defaultCanvasHeight = p[Keys.HEIGHT] ?: 1080,
            autoSave = p[Keys.AUTO_SAVE] ?: true,
            showGrid = p[Keys.GRID] ?: false,
            showRulers = p[Keys.RULERS] ?: false,
            snapToGuides = p[Keys.SNAP] ?: true
        )
    }

    val seededFlow: Flow<Boolean> = context.pixoraSettingsStore.data.map { it[Keys.SEEDED] ?: false }

    suspend fun markSeeded() { context.pixoraSettingsStore.edit { it[Keys.SEEDED] = true } }
    suspend fun setThemeMode(v: String) { context.pixoraSettingsStore.edit { it[Keys.THEME_MODE] = v } }
    suspend fun setAccent(v: String) { context.pixoraSettingsStore.edit { it[Keys.ACCENT] = v } }
    suspend fun setBackdrop(v: String) { context.pixoraSettingsStore.edit { it[Keys.BACKDROP] = v } }
    suspend fun setFont(v: String) { context.pixoraSettingsStore.edit { it[Keys.FONT] = v } }
    suspend fun setCompactToolbar(v: Boolean) { context.pixoraSettingsStore.edit { it[Keys.COMPACT] = v } }
    suspend fun setDefaultQuality(v: Int) { context.pixoraSettingsStore.edit { it[Keys.QUALITY] = v.coerceIn(50, 100) } }
    suspend fun setDefaultCanvasSize(w: Int, h: Int) {
        context.pixoraSettingsStore.edit {
            it[Keys.WIDTH] = w.coerceIn(256, 4096)
            it[Keys.HEIGHT] = h.coerceIn(256, 4096)
        }
    }
    suspend fun setAutoSave(v: Boolean) { context.pixoraSettingsStore.edit { it[Keys.AUTO_SAVE] = v } }
    suspend fun setShowGrid(v: Boolean) { context.pixoraSettingsStore.edit { it[Keys.GRID] = v } }
    suspend fun setShowRulers(v: Boolean) { context.pixoraSettingsStore.edit { it[Keys.RULERS] = v } }
    suspend fun setSnap(v: Boolean) { context.pixoraSettingsStore.edit { it[Keys.SNAP] = v } }
}
