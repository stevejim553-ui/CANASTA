package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.ShoppingListEntity
import com.example.model.ListCatalog
import com.example.ui.components.ItemEditorDialog
import com.example.ui.components.ItemEntryBar
import com.example.ui.components.ListEditorDialog
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    list: ShoppingListEntity?,
    items: List<ShoppingItemEntity>,
    categories: List<CategoryEntity>,
    themeMode: ThemeMode,
    onBack: () -> Unit,
    onUpdateList: (ShoppingListEntity, String, String, String, Boolean) -> Unit,
    onAddKeyboardItem: (name: String, quantity: String, categoryId: String?) -> Unit,
    onAddVoiceItems: (transcript: String, categoryId: String?) -> Unit,
    onToggleItem: (ShoppingItemEntity) -> Unit,
    onUpdateItem: (ShoppingItemEntity, String, String, String?) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onClearCompleted: () -> Unit,
    onNotifyMessage: (String) -> Unit
) {
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var showEditListDialog by remember { mutableStateOf(false) }

    if (list == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Lista") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                        }
                    }
                )
            }
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center
            ) {
                Text("Lista no encontrada")
            }
        }
        return
    }

    val colorOption = ListCatalog.colorOption(list.colorKey)
    val iconOption = ListCatalog.listIconOption(list.iconKey)
    val categoriesById = remember(categories) { categories.associateBy { it.id } }

    val pendingItems = remember(items) { items.filter { !it.isChecked } }
    val checkedItems = remember(items) { items.filter { it.isChecked } }
    val progress = if (items.isNotEmpty()) checkedItems.size.toFloat() / items.size.toFloat() else 0f

    val groupedPending = remember(pendingItems, categories, list.categoriesEnabled) {
        if (!list.categoriesEnabled) {
            emptyList()
        } else {
            val byCategory = pendingItems.groupBy { it.categoryId }
            val result = mutableListOf<Pair<CategoryEntity?, List<ShoppingItemEntity>>>()
            categories.forEach { cat ->
                val catItems = byCategory[cat.id]
                if (!catItems.isNullOrEmpty()) {
                    result.add(cat to catItems)
                }
            }
            val uncategorized = pendingItems.filter { it.categoryId == null || categoriesById[it.categoryId] == null }
            if (uncategorized.isNotEmpty()) {
                result.add(null to uncategorized)
            }
            result
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorOption.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconOption.icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = list.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${checkedItems.size} de ${items.size} completados",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showEditListDialog = true },
                            modifier = Modifier.testTag("edit_current_list_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Editar lista"
                            )
                        }
                    }
                )
                if (items.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = colorOption.accent,
                        trackColor = colorOption.accent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                    )
                }
            }
        },
        bottomBar = {
            ItemEntryBar(
                categoriesEnabled = list.categoriesEnabled,
                categories = categories,
                accentColor = colorOption.accent,
                onAddKeyboardItem = onAddKeyboardItem,
                onAddVoiceItems = onAddVoiceItems,
                onNotifyMessage = onNotifyMessage
            )
        }
    ) { innerPadding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colorOption.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingBasket,
                            contentDescription = null,
                            tint = colorOption.accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Text(
                        text = "Tu lista está vacía",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Escribe un artículo abajo o toca el botón del micrófono para dictar varios artículos por voz.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (list.categoriesEnabled) {
                    groupedPending.forEach { (category, catItems) ->
                        item(key = "header_${category?.id ?: "general"}") {
                            CategorySectionHeader(
                                category = category,
                                count = catItems.size
                            )
                        }
                        items(catItems, key = { it.id }) { item ->
                            ShoppingItemRow(
                                item = item,
                                category = item.categoryId?.let { categoriesById[it] },
                                showCategoryBadge = false,
                                accentColor = colorOption.accent,
                                onToggle = { onToggleItem(item) },
                                onEdit = { editingItem = item },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }
                } else {
                    items(pendingItems, key = { it.id }) { item ->
                        ShoppingItemRow(
                            item = item,
                            category = null,
                            showCategoryBadge = false,
                            accentColor = colorOption.accent,
                            onToggle = { onToggleItem(item) },
                            onEdit = { editingItem = item },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }

                if (checkedItems.isNotEmpty()) {
                    item(key = "completed_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Completados (${checkedItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onClearCompleted,
                                modifier = Modifier.testTag("clear_completed_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Destildar artículos completados",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Limpiar")
                            }
                        }
                    }

                    items(checkedItems, key = { it.id }) { item ->
                        ShoppingItemRow(
                            item = item,
                            category = if (list.categoriesEnabled) {
                                item.categoryId?.let { categoriesById[it] }
                            } else null,
                            showCategoryBadge = list.categoriesEnabled,
                            accentColor = colorOption.accent,
                            onToggle = { onToggleItem(item) },
                            onEdit = { editingItem = item },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        ItemEditorDialog(
            item = item,
            categoriesEnabled = list.categoriesEnabled,
            categories = categories,
            onDismiss = { editingItem = null },
            onConfirm = { name, quantity, categoryId ->
                editingItem = null
                onUpdateItem(item, name, quantity, categoryId)
            }
        )
    }

    if (showEditListDialog) {
        ListEditorDialog(
            existingList = list,
            themeMode = themeMode,
            onDismiss = { showEditListDialog = false },
            onConfirm = { name, colorKey, iconKey, categoriesEnabled ->
                showEditListDialog = false
                onUpdateList(list, name, colorKey, iconKey, categoriesEnabled)
            }
        )
    }
}

@Composable
private fun CategorySectionHeader(
    category: CategoryEntity?,
    count: Int
) {
    val color = category?.let { ListCatalog.colorOption(it.colorKey).accent }
        ?: MaterialTheme.colorScheme.onSurfaceVariant
    val icon = category?.let { ListCatalog.categoryIconOption(it.iconKey).icon }
        ?: Icons.Rounded.Category

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = category?.name ?: "General",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = "($count)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    category: CategoryEntity?,
    showCategoryBadge: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (item.isChecked) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isChecked) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .testTag("shopping_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = accentColor
                )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (item.quantity.isNotBlank() || (showCategoryBadge && category != null)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (item.quantity.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = item.quantity,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (showCategoryBadge && category != null) {
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_item_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Editar artículo",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_item_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Mover a la papelera",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
