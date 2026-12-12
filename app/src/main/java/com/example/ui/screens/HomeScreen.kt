package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ShoppingListEntity
import com.example.data.local.ShoppingListWithStats
import com.example.data.preferences.UserSettings
import com.example.model.ListCatalog
import com.example.ui.components.ListEditorDialog
import com.example.ui.components.SettingsGearDropdownMenu
import com.example.ui.theme.TextSizeOption
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    lists: List<ShoppingListWithStats>,
    settings: UserSettings,
    trashCount: Int,
    onOpenList: (String) -> Unit,
    onCreateList: (name: String, colorKey: String, iconKey: String, categoriesEnabled: Boolean) -> Unit,
    onUpdateList: (ShoppingListEntity, String, String, String, Boolean) -> Unit,
    onDeleteList: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectTextSize: (TextSizeOption) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenBackup: () -> Unit,
    isCheckingUpdates: Boolean,
    hasUpdateAvailable: Boolean,
    onCheckUpdatesClick: () -> Unit
) {
    var showGearMenu by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf<ShoppingListEntity?>(null) }
    var deletingList by remember { mutableStateOf<ShoppingListEntity?>(null) }

    val isDark = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = "Canasta",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val pendingTotal = lists.sumOf { (it.totalCount - it.checkedCount).coerceAtLeast(0) }
                        Text(
                            text = if (lists.isEmpty()) {
                                "Tus listas de compras"
                            } else {
                                "${lists.size} ${if (lists.size == 1) "lista" else "listas"} · $pendingTotal pendientes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onCheckUpdatesClick,
                        enabled = !isCheckingUpdates,
                        modifier = Modifier.testTag("check_updates_button")
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp
                            )
                        } else if (hasUpdateAvailable) {
                            BadgedBox(badge = { Badge() }) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = "Actualización disponible",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = "Buscar actualizaciones",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showGearMenu = true },
                            modifier = Modifier.testTag("settings_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Configuración y opciones",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        SettingsGearDropdownMenu(
                            expanded = showGearMenu,
                            onDismiss = { showGearMenu = false },
                            currentTheme = settings.themeMode,
                            currentTextSize = settings.textSizeOption,
                            trashCount = trashCount,
                            onSelectTheme = onSelectTheme,
                            onSelectTextSize = onSelectTextSize,
                            onOpenCategories = onOpenCategories,
                            onOpenTrash = onOpenTrash,
                            onOpenBackup = onOpenBackup,
                            hasUpdateAvailable = hasUpdateAvailable,
                            onCheckUpdates = onCheckUpdatesClick
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = { Text("Nueva lista") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("create_list_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (lists.isEmpty()) {
                EmptyHomeContent(
                    onCreateClick = { showCreateDialog = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                )
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = when {
                        maxWidth >= 840.dp -> 3
                        maxWidth >= 580.dp -> 2
                        else -> 1
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 100.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(lists, key = { it.list.id }) { item ->
                            ShoppingListCard(
                                stats = item,
                                isDark = isDark,
                                onClick = { onOpenList(item.list.id) },
                                onEdit = { editingList = item.list },
                                onDelete = { deletingList = item.list }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ListEditorDialog(
            existingList = null,
            themeMode = settings.themeMode,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, colorKey, iconKey, categoriesEnabled ->
                showCreateDialog = false
                onCreateList(name, colorKey, iconKey, categoriesEnabled)
            }
        )
    }

    editingList?.let { target ->
        ListEditorDialog(
            existingList = target,
            themeMode = settings.themeMode,
            onDismiss = { editingList = null },
            onConfirm = { name, colorKey, iconKey, categoriesEnabled ->
                editingList = null
                onUpdateList(target, name, colorKey, iconKey, categoriesEnabled)
            }
        )
    }

    deletingList?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingList = null },
            title = { Text("Eliminar lista") },
            text = {
                Text(
                    "¿Deseas eliminar \"${target.name}\"? Sus artículos se guardarán en la papelera durante 30 días por si necesitas recuperarlos."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingList = null
                        onDeleteList(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingList = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ShoppingListCard(
    stats: ShoppingListWithStats,
    isDark: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val list = stats.list
    val colorOption = ListCatalog.colorOption(list.colorKey)
    val iconOption = ListCatalog.listIconOption(list.iconKey)
    val cardColor = if (isDark) colorOption.containerDark else colorOption.containerLight
    val progress = if (stats.totalCount > 0) {
        stats.checkedCount.toFloat() / stats.totalCount.toFloat()
    } else 0f

    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        border = BorderStroke(1.2.dp, colorOption.accent.copy(alpha = 0.35f)),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("shopping_list_card_${list.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colorOption.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconOption.icon,
                        contentDescription = list.name,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = list.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (stats.totalCount == 0) {
                                "Sin artículos"
                            } else {
                                "${stats.checkedCount} de ${stats.totalCount} comprados"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (list.categoriesEnabled) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colorOption.accent.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Category,
                                        contentDescription = null,
                                        tint = colorOption.accent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Categorías",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorOption.accent
                                    )
                                }
                            }
                        }
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opciones de lista",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar lista") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Edit, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar lista") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (stats.totalCount > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = colorOption.accent,
                    trackColor = colorOption.accent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
private fun EmptyHomeContent(
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_basket),
            contentDescription = "Canasta de compras vacía",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Tu canasta está lista",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Crea tu primera lista con color, icono y categorías personalizadas, o dicta artículos por voz.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onCreateClick,
            modifier = Modifier.testTag("empty_create_list_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Crear primera lista")
        }
    }
}
