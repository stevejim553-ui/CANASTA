package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorKey: String = "emerald",
    val iconKey: String = "basket",
    val categoriesEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorKey: String = "emerald",
    val iconKey: String = "tag",
    val sortOrder: Int = 0
)

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val listId: String,
    val name: String,
    val quantity: String = "",
    val categoryId: String? = null,
    val isChecked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "deleted_items")
data class DeletedItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val originalItemId: String,
    val listId: String,
    val listName: String,
    val listColorKey: String,
    val listIconKey: String,
    val name: String,
    val quantity: String = "",
    val categoryId: String? = null,
    val categoryName: String? = null,
    val wasChecked: Boolean = false,
    val deletedAt: Long = System.currentTimeMillis()
)

data class ShoppingListWithStats(
    val list: ShoppingListEntity,
    val totalCount: Int,
    val checkedCount: Int
)
