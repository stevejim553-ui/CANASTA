package com.example.data

import android.net.Uri
import com.example.data.backup.BackupCategory
import com.example.data.backup.BackupDeletedItem
import com.example.data.backup.BackupItem
import com.example.data.backup.BackupList
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupSummary
import com.example.data.backup.CanastaBackupPayload
import com.example.data.local.CanastaDatabase
import com.example.data.local.CategoryEntity
import com.example.data.local.DeletedItemEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.ShoppingListEntity
import com.example.data.local.ShoppingListWithStats
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.UUID

class CanastaRepository(
    private val database: CanastaDatabase,
    private val preferences: UserPreferencesRepository,
    private val backupManager: BackupManager
) {
    private val listDao = database.shoppingListDao()
    private val itemDao = database.shoppingItemDao()
    private val categoryDao = database.categoryDao()
    private val deletedDao = database.deletedItemDao()
    private val backupMutex = Mutex()

    val settingsFlow = preferences.settingsFlow

    val listsWithStatsFlow: Flow<List<ShoppingListWithStats>> = combine(
        listDao.observeAllLists(),
        itemDao.observeAllItems()
    ) { lists, items ->
        val grouped = items.groupBy { it.listId }
        lists.map { list ->
            val listItems = grouped[list.id].orEmpty()
            ShoppingListWithStats(
                list = list,
                totalCount = listItems.size,
                checkedCount = listItems.count { it.isChecked }
            )
        }
    }

    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()

    fun observeList(listId: String): Flow<ShoppingListEntity?> = listDao.observeListById(listId)

    fun observeItemsForList(listId: String): Flow<List<ShoppingItemEntity>> =
        itemDao.observeItemsForList(listId)

    fun observeDeletedItemsLast30Days(): Flow<List<DeletedItemEntity>> {
        val cutoff = System.currentTimeMillis() - THIRTY_DAYS_MILLIS
        return deletedDao.observeRecentDeletedItems(cutoff)
    }

    suspend fun initializeApp() {
        purgeExpiredTrashInternal()
        if (!preferences.hasSeededDefaults() && categoryDao.getCategoryCount() == 0) {
            categoryDao.insertCategories(defaultCategories())
            preferences.markDefaultsSeeded()
            performAutoBackup()
        } else if (!backupManager.getAutoBackupFile().exists()) {
            performAutoBackup()
        }
    }

    suspend fun purgeExpiredTrash() {
        purgeExpiredTrashInternal()
        performAutoBackup()
    }

    private suspend fun purgeExpiredTrashInternal() {
        val cutoff = System.currentTimeMillis() - THIRTY_DAYS_MILLIS
        deletedDao.purgeOlderThan(cutoff)
    }

    suspend fun createList(
        name: String,
        colorKey: String,
        iconKey: String,
        categoriesEnabled: Boolean
    ): String {
        val now = System.currentTimeMillis()
        val entity = ShoppingListEntity(
            name = name.trim(),
            colorKey = colorKey,
            iconKey = iconKey,
            categoriesEnabled = categoriesEnabled,
            createdAt = now,
            updatedAt = now
        )
        listDao.insertList(entity)
        performAutoBackup()
        return entity.id
    }

    suspend fun updateList(
        list: ShoppingListEntity,
        name: String,
        colorKey: String,
        iconKey: String,
        categoriesEnabled: Boolean
    ) {
        val updated = list.copy(
            name = name.trim(),
            colorKey = colorKey,
            iconKey = iconKey,
            categoriesEnabled = categoriesEnabled,
            updatedAt = System.currentTimeMillis()
        )
        listDao.updateList(updated)
        performAutoBackup()
    }

    suspend fun deleteList(listId: String) {
        val list = listDao.getListById(listId) ?: return
        val items = itemDao.getItemsForListOnce(listId)
        val categoriesById = categoryDao.getAllCategoriesOnce().associateBy { it.id }
        val now = System.currentTimeMillis()
        if (items.isNotEmpty()) {
            val trashEntries = items.map { item ->
                DeletedItemEntity(
                    originalItemId = item.id,
                    listId = list.id,
                    listName = list.name,
                    listColorKey = list.colorKey,
                    listIconKey = list.iconKey,
                    name = item.name,
                    quantity = item.quantity,
                    categoryId = item.categoryId,
                    categoryName = item.categoryId?.let { categoriesById[it]?.name },
                    wasChecked = item.isChecked,
                    deletedAt = now
                )
            }
            deletedDao.insertDeletedItems(trashEntries)
        }
        itemDao.deleteItemsByListId(listId)
        listDao.deleteListById(listId)
        performAutoBackup()
    }

    suspend fun addItem(
        listId: String,
        name: String,
        quantity: String = "",
        categoryId: String? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        val item = ShoppingItemEntity(
            listId = listId,
            name = trimmed,
            quantity = quantity.trim(),
            categoryId = categoryId,
            isChecked = false,
            createdAt = now,
            updatedAt = now
        )
        itemDao.insertItem(item)
        touchList(listId, now)
        performAutoBackup()
    }

    suspend fun addItemsFromVoice(
        listId: String,
        spokenText: String,
        defaultCategoryId: String? = null
    ): Int {
        val parsed = parseSpokenItems(spokenText)
        if (parsed.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val entities = parsed.mapIndexed { index, itemName ->
            ShoppingItemEntity(
                listId = listId,
                name = itemName,
                quantity = "",
                categoryId = defaultCategoryId,
                isChecked = false,
                createdAt = now + index,
                updatedAt = now + index
            )
        }
        itemDao.insertItems(entities)
        touchList(listId, now)
        performAutoBackup()
        return entities.size
    }

    suspend fun toggleItemChecked(item: ShoppingItemEntity) {
        val now = System.currentTimeMillis()
        itemDao.updateItem(item.copy(isChecked = !item.isChecked, updatedAt = now))
        touchList(item.listId, now)
        performAutoBackup()
    }

    suspend fun updateItem(
        item: ShoppingItemEntity,
        name: String,
        quantity: String,
        categoryId: String?
    ) {
        val now = System.currentTimeMillis()
        itemDao.updateItem(
            item.copy(
                name = name.trim(),
                quantity = quantity.trim(),
                categoryId = categoryId,
                updatedAt = now
            )
        )
        touchList(item.listId, now)
        performAutoBackup()
    }

    suspend fun deleteItemToTrash(item: ShoppingItemEntity) {
        val list = listDao.getListById(item.listId)
        val categoriesById = categoryDao.getAllCategoriesOnce().associateBy { it.id }
        val now = System.currentTimeMillis()
        val trashEntry = DeletedItemEntity(
            originalItemId = item.id,
            listId = item.listId,
            listName = list?.name ?: "Lista eliminada",
            listColorKey = list?.colorKey ?: "emerald",
            listIconKey = list?.iconKey ?: "basket",
            name = item.name,
            quantity = item.quantity,
            categoryId = item.categoryId,
            categoryName = item.categoryId?.let { categoriesById[it]?.name },
            wasChecked = item.isChecked,
            deletedAt = now
        )
        deletedDao.insertDeletedItem(trashEntry)
        itemDao.deleteItemById(item.id)
        touchList(item.listId, now)
        performAutoBackup()
    }

    suspend fun uncheckCompletedItems(listId: String): Int {
        val now = System.currentTimeMillis()
        val updatedCount = itemDao.uncheckCompletedItems(listId, now)
        if (updatedCount > 0) {
            touchList(listId, now)
            performAutoBackup()
        }
        return updatedCount
    }

    suspend fun restoreDeletedItems(deletedIds: List<String>): Int {
        if (deletedIds.isEmpty()) return 0
        val toRestore = deletedDao.getDeletedItemsByIds(deletedIds)
        if (toRestore.isEmpty()) return 0

        val existingListIds = listDao.getAllListsOnce().map { it.id }.toMutableSet()
        val existingCategoryIds = categoryDao.getAllCategoriesOnce().map { it.id }.toSet()
        val now = System.currentTimeMillis()

        val itemsToInsert = mutableListOf<ShoppingItemEntity>()
        toRestore.forEach { deleted ->
            if (!existingListIds.contains(deleted.listId)) {
                listDao.insertList(
                    ShoppingListEntity(
                        id = deleted.listId,
                        name = deleted.listName,
                        colorKey = deleted.listColorKey,
                        iconKey = deleted.listIconKey,
                        categoriesEnabled = deleted.categoryId != null,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                existingListIds.add(deleted.listId)
            } else {
                touchList(deleted.listId, now)
            }

            itemsToInsert.add(
                ShoppingItemEntity(
                    id = UUID.randomUUID().toString(),
                    listId = deleted.listId,
                    name = deleted.name,
                    quantity = deleted.quantity,
                    categoryId = deleted.categoryId?.takeIf { existingCategoryIds.contains(it) },
                    isChecked = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        itemDao.insertItems(itemsToInsert)
        deletedDao.deleteByIds(toRestore.map { it.id })
        performAutoBackup()
        return itemsToInsert.size
    }

    suspend fun permanentlyDeleteTrashItems(deletedIds: List<String>) {
        if (deletedIds.isEmpty()) return
        deletedDao.deleteByIds(deletedIds)
        performAutoBackup()
    }

    suspend fun emptyTrash() {
        deletedDao.deleteAllDeletedItems()
        performAutoBackup()
    }

    suspend fun createCategory(name: String, colorKey: String, iconKey: String) {
        val current = categoryDao.getAllCategoriesOnce()
        val maxOrder = current.maxOfOrNull { it.sortOrder } ?: 0
        categoryDao.insertCategory(
            CategoryEntity(
                name = name.trim(),
                colorKey = colorKey,
                iconKey = iconKey,
                sortOrder = maxOrder + 1
            )
        )
        performAutoBackup()
    }

    suspend fun updateCategory(
        category: CategoryEntity,
        name: String,
        colorKey: String,
        iconKey: String
    ) {
        categoryDao.updateCategory(
            category.copy(
                name = name.trim(),
                colorKey = colorKey,
                iconKey = iconKey
            )
        )
        performAutoBackup()
    }

    suspend fun deleteCategory(categoryId: String) {
        itemDao.clearCategoryFromItems(categoryId)
        categoryDao.deleteCategoryById(categoryId)
        performAutoBackup()
    }

    suspend fun exportManualBackup(uri: Uri): Result<BackupSummary> {
        val payload = buildBackupPayload()
        val result = backupManager.exportToUri(uri, payload)
        if (result.isSuccess) {
            preferences.setLastManualBackupAt(payload.exportedAt)
        }
        return result
    }

    suspend fun inspectAutoBackup(): BackupSummary? = backupManager.inspectAutoBackup()

    suspend fun restoreFromAutoBackup(): Result<BackupSummary> {
        val readResult = backupManager.readAutoBackup()
        return readResult.fold(
            onSuccess = { (payload, summary) ->
                applyBackupPayload(payload)
                Result.success(summary)
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun inspectExternalBackup(uri: Uri): Result<Pair<CanastaBackupPayload, BackupSummary>> {
        return backupManager.readFromUri(uri)
    }

    suspend fun restoreFromPayload(payload: CanastaBackupPayload): BackupSummary {
        applyBackupPayload(payload)
        return BackupSummary(
            exportedAt = payload.exportedAt,
            listCount = payload.lists.size,
            itemCount = payload.items.size,
            categoryCount = payload.categories.size,
            deletedCount = payload.deletedItems.size,
            fileSizeBytes = backupManager.getAutoBackupFile().length()
        )
    }

    private suspend fun applyBackupPayload(payload: CanastaBackupPayload) {
        val cutoff = System.currentTimeMillis() - THIRTY_DAYS_MILLIS
        val lists = payload.lists.map {
            ShoppingListEntity(
                id = it.id,
                name = it.name,
                colorKey = it.colorKey,
                iconKey = it.iconKey,
                categoriesEnabled = it.categoriesEnabled,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val categories = payload.categories.map {
            CategoryEntity(
                id = it.id,
                name = it.name,
                colorKey = it.colorKey,
                iconKey = it.iconKey,
                sortOrder = it.sortOrder
            )
        }
        val items = payload.items.map {
            ShoppingItemEntity(
                id = it.id,
                listId = it.listId,
                name = it.name,
                quantity = it.quantity,
                categoryId = it.categoryId,
                isChecked = it.isChecked,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val deleted = payload.deletedItems
            .filter { it.deletedAt >= cutoff }
            .map {
                DeletedItemEntity(
                    id = it.id,
                    originalItemId = it.originalItemId,
                    listId = it.listId,
                    listName = it.listName,
                    listColorKey = it.listColorKey,
                    listIconKey = it.listIconKey,
                    name = it.name,
                    quantity = it.quantity,
                    categoryId = it.categoryId,
                    categoryName = it.categoryName,
                    wasChecked = it.wasChecked,
                    deletedAt = it.deletedAt
                )
            }

        database.replaceAllFromBackup(lists, categories, items, deleted)
        preferences.markDefaultsSeeded()
        performAutoBackup()
    }

    suspend fun performAutoBackup() {
        backupMutex.withLock {
            val payload = buildBackupPayload()
            val result = backupManager.writeAutoBackup(payload)
            if (result.isSuccess) {
                preferences.setLastAutoBackupAt(payload.exportedAt)
            }
        }
    }

    private suspend fun buildBackupPayload(): CanastaBackupPayload {
        val now = System.currentTimeMillis()
        val cutoff = now - THIRTY_DAYS_MILLIS
        val lists = listDao.getAllListsOnce().map {
            BackupList(
                id = it.id,
                name = it.name,
                colorKey = it.colorKey,
                iconKey = it.iconKey,
                categoriesEnabled = it.categoriesEnabled,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val categories = categoryDao.getAllCategoriesOnce().map {
            BackupCategory(
                id = it.id,
                name = it.name,
                colorKey = it.colorKey,
                iconKey = it.iconKey,
                sortOrder = it.sortOrder
            )
        }
        val items = itemDao.getAllItemsOnce().map {
            BackupItem(
                id = it.id,
                listId = it.listId,
                name = it.name,
                quantity = it.quantity,
                categoryId = it.categoryId,
                isChecked = it.isChecked,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val deletedItems = deletedDao.getAllDeletedItemsOnce()
            .filter { it.deletedAt >= cutoff }
            .map {
                BackupDeletedItem(
                    id = it.id,
                    originalItemId = it.originalItemId,
                    listId = it.listId,
                    listName = it.listName,
                    listColorKey = it.listColorKey,
                    listIconKey = it.listIconKey,
                    name = it.name,
                    quantity = it.quantity,
                    categoryId = it.categoryId,
                    categoryName = it.categoryName,
                    wasChecked = it.wasChecked,
                    deletedAt = it.deletedAt
                )
            }
        return CanastaBackupPayload(
            version = 1,
            exportedAt = now,
            lists = lists,
            categories = categories,
            items = items,
            deletedItems = deletedItems
        )
    }

    private suspend fun touchList(listId: String, timestamp: Long) {
        val list = listDao.getListById(listId) ?: return
        listDao.updateList(list.copy(updatedAt = timestamp))
    }

    fun parseSpokenItems(spokenText: String): List<String> {
        val normalized = spokenText.trim()
        if (normalized.isEmpty()) return emptyList()
        return normalized
            .split(Regex("[,;\\n]+|\\s+(?:y|e)\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { item ->
                item.replaceFirstChar { char ->
                    if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
                }
            }
    }

    private fun defaultCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = "cat_produce", name = "Frutas y Verduras", colorKey = "emerald", iconKey = "eco", sortOrder = 1),
        CategoryEntity(id = "cat_dairy", name = "Lácteos y Huevos", colorKey = "amber", iconKey = "egg", sortOrder = 2),
        CategoryEntity(id = "cat_meat", name = "Carnes y Pescados", colorKey = "terracotta", iconKey = "kitchen", sortOrder = 3),
        CategoryEntity(id = "cat_bakery", name = "Panadería", colorKey = "cocoa", iconKey = "bakery", sortOrder = 4),
        CategoryEntity(id = "cat_pantry", name = "Despensa", colorKey = "olive", iconKey = "pantry", sortOrder = 5),
        CategoryEntity(id = "cat_drinks", name = "Bebidas", colorKey = "ocean", iconKey = "drinks", sortOrder = 6),
        CategoryEntity(id = "cat_cleaning", name = "Limpieza", colorKey = "teal", iconKey = "cleaning", sortOrder = 7),
        CategoryEntity(id = "cat_hygiene", name = "Higiene Personal", colorKey = "plum", iconKey = "hygiene", sortOrder = 8),
        CategoryEntity(id = "cat_other", name = "Otros", colorKey = "indigo", iconKey = "tag", sortOrder = 9)
    )

    companion object {
        const val THIRTY_DAYS_MILLIS = 30L * 24L * 60L * 60L * 1000L
    }
}
