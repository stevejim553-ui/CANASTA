package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [
        ShoppingListEntity::class,
        CategoryEntity::class,
        ShoppingItemEntity::class,
        DeletedItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CanastaDatabase : RoomDatabase() {
    abstract fun shoppingListDao(): ShoppingListDao
    abstract fun categoryDao(): CategoryDao
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun deletedItemDao(): DeletedItemDao

    suspend fun replaceAllFromBackup(
        lists: List<ShoppingListEntity>,
        categories: List<CategoryEntity>,
        items: List<ShoppingItemEntity>,
        deletedItems: List<DeletedItemEntity>
    ) {
        withTransaction {
            shoppingItemDao().deleteAllItems()
            shoppingListDao().deleteAllLists()
            categoryDao().deleteAllCategories()
            deletedItemDao().deleteAllDeletedItems()

            if (categories.isNotEmpty()) categoryDao().insertCategories(categories)
            if (lists.isNotEmpty()) shoppingListDao().insertLists(lists)
            if (items.isNotEmpty()) shoppingItemDao().insertItems(items)
            if (deletedItems.isNotEmpty()) deletedItemDao().insertDeletedItems(deletedItems)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: CanastaDatabase? = null

        fun getInstance(context: Context): CanastaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CanastaDatabase::class.java,
                    "canasta_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
