package com.example.data.backup

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CanastaBackupPayload(
    val version: Int = 1,
    val exportedAt: Long,
    val lists: List<BackupList>,
    val categories: List<BackupCategory>,
    val items: List<BackupItem>,
    val deletedItems: List<BackupDeletedItem>
)

@JsonClass(generateAdapter = true)
data class BackupList(
    val id: String,
    val name: String,
    val colorKey: String,
    val iconKey: String,
    val categoriesEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupCategory(
    val id: String,
    val name: String,
    val colorKey: String,
    val iconKey: String,
    val sortOrder: Int
)

@JsonClass(generateAdapter = true)
data class BackupItem(
    val id: String,
    val listId: String,
    val name: String,
    val quantity: String,
    val categoryId: String?,
    val isChecked: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupDeletedItem(
    val id: String,
    val originalItemId: String,
    val listId: String,
    val listName: String,
    val listColorKey: String,
    val listIconKey: String,
    val name: String,
    val quantity: String,
    val categoryId: String?,
    val categoryName: String?,
    val wasChecked: Boolean,
    val deletedAt: Long
)

data class BackupSummary(
    val exportedAt: Long,
    val listCount: Int,
    val itemCount: Int,
    val categoryCount: Int,
    val deletedCount: Int,
    val fileSizeBytes: Long
)
