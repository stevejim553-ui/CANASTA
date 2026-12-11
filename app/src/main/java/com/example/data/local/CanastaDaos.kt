package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingListDao {
    @Query("SELECT * FROM shopping_lists ORDER BY updatedAt DESC")
    fun observeAllLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    fun observeListById(listId: String): Flow<ShoppingListEntity?>

    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    suspend fun getListById(listId: String): ShoppingListEntity?

    @Query("SELECT * FROM shopping_lists ORDER BY updatedAt DESC")
    suspend fun getAllListsOnce(): List<ShoppingListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLists(lists: List<ShoppingListEntity>)

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteListById(listId: String)

    @Query("DELETE FROM shopping_lists")
    suspend fun deleteAllLists()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategoryById(categoryId: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}

@Dao
interface ShoppingItemDao {
    @Query("SELECT * FROM shopping_items ORDER BY isChecked ASC, createdAt DESC")
    fun observeAllItems(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY isChecked ASC, createdAt DESC")
    fun observeItemsForList(listId: String): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId")
    suspend fun getItemsForListOnce(listId: String): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items")
    suspend fun getAllItemsOnce(): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE id = :itemId LIMIT 1")
    suspend fun getItemById(itemId: String): ShoppingItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ShoppingItemEntity>)

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("UPDATE shopping_items SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategoryFromItems(categoryId: String)

    @Query("UPDATE shopping_items SET isChecked = 0, updatedAt = :updatedAt WHERE listId = :listId AND isChecked = 1")
    suspend fun uncheckCompletedItems(listId: String, updatedAt: Long): Int

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: String)

    @Query("DELETE FROM shopping_items WHERE listId = :listId")
    suspend fun deleteItemsByListId(listId: String)

    @Query("DELETE FROM shopping_items")
    suspend fun deleteAllItems()
}

@Dao
interface DeletedItemDao {
    @Query("SELECT * FROM deleted_items WHERE deletedAt >= :cutoffMillis ORDER BY deletedAt DESC")
    fun observeRecentDeletedItems(cutoffMillis: Long): Flow<List<DeletedItemEntity>>

    @Query("SELECT * FROM deleted_items")
    suspend fun getAllDeletedItemsOnce(): List<DeletedItemEntity>

    @Query("SELECT * FROM deleted_items WHERE id IN (:ids)")
    suspend fun getDeletedItemsByIds(ids: List<String>): List<DeletedItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedItem(item: DeletedItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedItems(items: List<DeletedItemEntity>)

    @Query("DELETE FROM deleted_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM deleted_items WHERE deletedAt < :cutoffMillis")
    suspend fun purgeOlderThan(cutoffMillis: Long)

    @Query("DELETE FROM deleted_items")
    suspend fun deleteAllDeletedItems()
}
