package com.example.data.repository

import android.net.Uri
import com.example.core.engine.AdjustmentValues
import com.example.core.engine.BitmapRenderer
import com.example.core.engine.DocumentJsonCodec
import com.example.core.engine.EffectItem
import com.example.core.engine.EffectType
import com.example.core.engine.ImageStorageManager
import com.example.core.engine.PixoraDocument
import com.example.core.engine.TemplateCatalog
import com.example.core.engine.newId
import com.example.data.local.AssetEntity
import com.example.data.local.FolderEntity
import com.example.data.local.PixoraDatabase
import com.example.data.local.PresetEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class PixoraRepository(
    private val db: PixoraDatabase,
    val storage: ImageStorageManager,
    val renderer: BitmapRenderer,
    val settings: SettingsDataStore
) {
    val projects: Flow<List<ProjectEntity>> = db.projectDao().observeProjects()
    val userTemplates: Flow<List<ProjectEntity>> = db.projectDao().observeUserTemplates()
    val folders: Flow<List<FolderEntity>> = db.folderDao().observeFolders()
    val presets: Flow<List<PresetEntity>> = db.presetDao().observePresets()
    val assets: Flow<List<AssetEntity>> = db.assetDao().observeAssets()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (settings.seededFlow.first()) return@withContext
        val now = System.currentTimeMillis()
        if (db.presetDao().countPresets() == 0) {
            val starters = listOf(
                Triple("Golden Portra", "Film", 0xFFD97757L) to (AdjustmentValues(filterId = "film_portra", filterIntensity = 0.8f, temperature = 0.14f, contrast = 0.08f, grain = 0.14f) to emptyList<EffectItem>()),
                Triple("Midnight Teal", "Cinematic", 0xFF0F766EL) to (AdjustmentValues(filterId = "cine_teal_orange", filterIntensity = 0.85f, contrast = 0.18f, shadows = 0.12f, vignette = 0.25f) to emptyList()),
                Triple("Silver Gallery", "B&W", 0xFF334155L) to (AdjustmentValues(filterId = "bw_tri_x", filterIntensity = 0.95f, contrast = 0.22f, clarity = 0.2f, grain = 0.18f) to emptyList()),
                Triple("Soft Oat Editorial", "Minimal", 0xFFA8A29EL) to (AdjustmentValues(filterId = "aes_oat", filterIntensity = 0.7f, brightness = 0.06f, saturation = -0.1f) to emptyList()),
                Triple("Prism Glow", "Dreamy", 0xFF6366F1L) to (AdjustmentValues(filterId = "dream_pastel", filterIntensity = 0.55f, vibrance = 0.18f) to listOf(EffectItem(type = EffectType.GLOW, intensity = 0.28f)))
            )
            starters.forEachIndexed { idx, (meta, payload) ->
                db.presetDao().upsert(
                    PresetEntity(
                        id = "preset_seed_$idx",
                        name = meta.first,
                        category = meta.second,
                        payloadJson = DocumentJsonCodec.encodePresetPayload(payload.first, payload.second),
                        isFavorite = idx < 3,
                        accentColor = meta.third,
                        createdAt = now - idx * 1000L
                    )
                )
            }
        }
        // Seed 2 starter editable projects from bundled templates so the user immediately has rich studio work to open & explore
        if (db.projectDao().countProjects() == 0) {
            val firstTpl = TemplateCatalog.all[0].buildDocument().copy(updatedAt = now - 60_000L)
            val secondTpl = TemplateCatalog.all[2].buildDocument().copy(updatedAt = now - 300_000L)
            saveDocument(firstTpl)
            saveDocument(secondTpl)
        }
        settings.markSeeded()
    }

    suspend fun getDocument(id: String): PixoraDocument? = withContext(Dispatchers.IO) {
        db.projectDao().getById(id)?.let { runCatching { DocumentJsonCodec.decodeDocument(it.documentJson) }.getOrNull() }
    }

    suspend fun saveDocument(
        doc: PixoraDocument,
        isTemplate: Boolean = false,
        templateCategory: String? = null
    ): ProjectEntity = withContext(Dispatchers.IO) {
        val updated = doc.copy(updatedAt = System.currentTimeMillis())
        val existing = db.projectDao().getById(updated.id)
        val thumbBmp = runCatching { renderer.render(updated, maxDim = 480) }.getOrNull()
        val thumbPath = if (thumbBmp != null) {
            storage.saveThumbnail(updated.id, thumbBmp).also { thumbBmp.recycle() }
        } else existing?.thumbnailPath

        val entity = ProjectEntity(
            id = updated.id,
            name = updated.name,
            width = updated.width,
            height = updated.height,
            layerCount = updated.layers.size,
            documentJson = DocumentJsonCodec.encodeDocument(updated),
            thumbnailPath = thumbPath,
            folderId = existing?.folderId,
            isFavorite = existing?.isFavorite ?: false,
            isTemplate = isTemplate || (existing?.isTemplate ?: false),
            templateCategory = templateCategory ?: existing?.templateCategory,
            createdAt = existing?.createdAt ?: updated.createdAt,
            updatedAt = updated.updatedAt
        )
        db.projectDao().upsert(entity)
        entity
    }

    suspend fun duplicateProject(id: String, asTemplate: Boolean = false): ProjectEntity? = withContext(Dispatchers.IO) {
        val doc = getDocument(id) ?: return@withContext null
        val copy = doc.copy(
            id = newId("proj"),
            name = "${doc.name} Copy",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        saveDocument(copy, isTemplate = asTemplate, templateCategory = if (asTemplate) "Custom" else null)
    }

    suspend fun instantiateTemplate(doc: PixoraDocument, nameOverride: String? = null): ProjectEntity {
        val fresh = doc.copy(
            id = newId("proj"),
            name = nameOverride ?: doc.name,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        return saveDocument(fresh, isTemplate = false)
    }

    suspend fun deleteProject(id: String) = db.projectDao().deleteById(id)
    suspend fun setProjectFavorite(id: String, fav: Boolean) = db.projectDao().setFavorite(id, fav)
    suspend fun renameProject(id: String, name: String) {
        val existing = getDocument(id)
        if (existing != null) {
            saveDocument(existing.copy(name = name))
        } else {
            db.projectDao().rename(id, name, System.currentTimeMillis())
        }
    }
    suspend fun moveProjectToFolder(id: String, folderId: String?) = db.projectDao().moveToFolder(id, folderId)

    suspend fun createFolder(name: String, colorHex: Long) {
        db.folderDao().upsert(FolderEntity(newId("fld"), name.trim(), colorHex, System.currentTimeMillis()))
    }

    suspend fun deleteFolder(id: String) {
        db.projectDao().clearFolder(id)
        db.folderDao().deleteById(id)
    }

    suspend fun savePreset(name: String, category: String, adj: AdjustmentValues, effects: List<EffectItem>, accent: Long = 0xFF2F6BFF) {
        db.presetDao().upsert(
            PresetEntity(
                id = newId("pre"),
                name = name.trim().ifBlank { "Custom Preset" },
                category = category,
                payloadJson = DocumentJsonCodec.encodePresetPayload(adj, effects),
                isFavorite = false,
                accentColor = accent,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun importPresetJson(name: String, rawJson: String): Boolean {
        return runCatching {
            val (adj, fx) = DocumentJsonCodec.decodePresetPayload(rawJson)
            savePreset(name.substringBeforeLast('.'), "Imported", adj, fx, 0xFF10B981)
            true
        }.getOrDefault(false)
    }

    suspend fun togglePresetFavorite(id: String, fav: Boolean) = db.presetDao().setFavorite(id, fav)
    suspend fun deletePreset(id: String) = db.presetDao().deleteById(id)

    suspend fun importAssetImage(uri: Uri, kind: String = "image"): AssetEntity? {
        val path = storage.importImageUri(uri) ?: return null
        val name = uri.lastPathSegment?.substringAfterLast('/')?.take(28) ?: "Imported Photo"
        val entity = AssetEntity(newId("ast"), name, kind, path, System.currentTimeMillis())
        db.assetDao().upsert(entity)
        return entity
    }

    suspend fun importAssetFont(uri: Uri): AssetEntity? {
        val (name, path) = storage.importFontUri(uri) ?: return null
        val entity = AssetEntity(newId("fnt"), name, "font", path, System.currentTimeMillis())
        db.assetDao().upsert(entity)
        return entity
    }

    suspend fun deleteAsset(id: String) = db.assetDao().deleteById(id)
}
