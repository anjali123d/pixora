package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val layerCount: Int,
    val documentJson: String,
    val thumbnailPath: String?,
    val folderId: String? = null,
    val isFavorite: Boolean = false,
    val isTemplate: Boolean = false,
    val templateCategory: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val createdAt: Long
)

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val payloadJson: String,
    val isFavorite: Boolean = false,
    val accentColor: Long = 0xFF2F6BFF,
    val createdAt: Long
)

@Entity(tableName = "assets")
data class AssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String, // "image", "sticker_png", "font"
    val filePath: String,
    val createdAt: Long
)
