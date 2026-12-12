package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.CanastaRepository
import com.example.data.backup.BackupManager
import com.example.data.local.CanastaDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.update.ApkUpdateDownloader
import com.example.ui.CanastaViewModel
import com.example.ui.CanastaViewModelFactory
import com.example.ui.UpdateDownloadState
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ListDetailScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.CanastaTheme
import java.io.File

private object Routes {
    const val HOME = "home"
    const val LIST_DETAIL = "list_detail/{listId}"
    const val CATEGORIES = "categories"
    const val TRASH = "trash"
    const val BACKUP = "backup"

    fun listDetail(listId: String) = "list_detail/$listId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = CanastaDatabase.getInstance(applicationContext)
        val preferences = UserPreferencesRepository(applicationContext)
        val backupManager = BackupManager(applicationContext)
        val repository = CanastaRepository(database, preferences, backupManager)
        val apkDownloader = ApkUpdateDownloader(applicationContext)
        val factory = CanastaViewModelFactory(repository, preferences, apkDownloader)

        setContent {
            CanastaApp(factory = factory)
        }
    }
}

@Composable
fun CanastaApp(factory: CanastaViewModelFactory) {
    val viewModel: CanastaViewModel = viewModel(factory = factory)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val listsWithStats by viewModel.listsWithStats.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val deletedItems by viewModel.deletedItems.collectAsStateWithLifecycle()
    val autoBackupSummary by viewModel.autoBackupSummary.collectAsStateWithLifecycle()
    val pendingExternalRestore by viewModel.pendingExternalRestore.collectAsStateWithLifecycle()
    val isCheckingUpdates by viewModel.isCheckingUpdates.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val showUpdateAvailableDialog by viewModel.showUpdateAvailableDialog.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    var hasInstallPermission by remember { mutableStateOf(canRequestPackageInstallsCompat(context)) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val granted = canRequestPackageInstallsCompat(context)
        hasInstallPermission = granted
        val fileToInstall = pendingInstallFile
            ?: (updateDownloadState as? UpdateDownloadState.ReadyToInstall)?.apkFile
        if (granted && fileToInstall != null) {
            pendingInstallFile = null
            if (!launchApkInstaller(context, fileToInstall)) {
                viewModel.notifyMessage("No se pudo abrir el instalador de paquetes")
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasInstallPermission = canRequestPackageInstallsCompat(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.installApkEvents.collect { apkFile ->
            val granted = canRequestPackageInstallsCompat(context)
            hasInstallPermission = granted
            if (granted) {
                if (!launchApkInstaller(context, apkFile)) {
                    viewModel.notifyMessage("No se pudo abrir el instalador de paquetes")
                }
            } else {
                pendingInstallFile = apkFile
            }
        }
    }

    CanastaTheme(
        themeMode = settings.themeMode,
        textSizeOption = settings.textSizeOption
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        lists = listsWithStats,
                        settings = settings,
                        trashCount = deletedItems.size,
                        onOpenList = { listId ->
                            navController.navigate(Routes.listDetail(listId))
                        },
                        onCreateList = { name, colorKey, iconKey, categoriesEnabled ->
                            viewModel.createList(name, colorKey, iconKey, categoriesEnabled) { newId ->
                                navController.navigate(Routes.listDetail(newId))
                            }
                        },
                        onUpdateList = { list, name, colorKey, iconKey, categoriesEnabled ->
                            viewModel.updateList(list, name, colorKey, iconKey, categoriesEnabled)
                        },
                        onDeleteList = { listId ->
                            viewModel.deleteList(listId)
                        },
                        onSelectTheme = { mode ->
                            viewModel.setThemeMode(mode)
                        },
                        onSelectTextSize = { size ->
                            viewModel.setTextSize(size)
                        },
                        onOpenCategories = {
                            navController.navigate(Routes.CATEGORIES)
                        },
                        onOpenTrash = {
                            navController.navigate(Routes.TRASH)
                        },
                        onOpenBackup = {
                            navController.navigate(Routes.BACKUP)
                        },
                        isCheckingUpdates = isCheckingUpdates,
                        hasUpdateAvailable = availableUpdate != null,
                        onCheckUpdatesClick = {
                            viewModel.onManualUpdateIconClick()
                        }
                    )
                }

                composable(
                    route = Routes.LIST_DETAIL,
                    arguments = listOf(navArgument("listId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val listId = backStackEntry.arguments?.getString("listId") ?: ""
                    val list by viewModel.observeList(listId).collectAsStateWithLifecycle(initialValue = null)
                    val items by viewModel.observeItemsForList(listId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    ListDetailScreen(
                        list = list,
                        items = items,
                        categories = categories,
                        themeMode = settings.themeMode,
                        onBack = { navController.popBackStack() },
                        onUpdateList = { target, name, colorKey, iconKey, categoriesEnabled ->
                            viewModel.updateList(target, name, colorKey, iconKey, categoriesEnabled)
                        },
                        onAddKeyboardItem = { name, quantity, categoryId ->
                            viewModel.addItem(listId, name, quantity, categoryId)
                        },
                        onAddVoiceItems = { transcript, categoryId ->
                            viewModel.addItemsFromVoice(listId, transcript, categoryId)
                        },
                        onToggleItem = { item ->
                            viewModel.toggleItem(item)
                        },
                        onUpdateItem = { item, name, quantity, categoryId ->
                            viewModel.updateItem(item, name, quantity, categoryId)
                        },
                        onDeleteItem = { item ->
                            viewModel.deleteItemToTrash(item)
                        },
                        onClearCompleted = {
                            viewModel.uncheckAllCompleted(listId)
                        },
                        onNotifyMessage = { msg ->
                            viewModel.notifyMessage(msg)
                        }
                    )
                }

                composable(Routes.CATEGORIES) {
                    CategoriesScreen(
                        categories = categories,
                        onBack = { navController.popBackStack() },
                        onCreateCategory = { name, colorKey, iconKey ->
                            viewModel.createCategory(name, colorKey, iconKey)
                        },
                        onUpdateCategory = { cat, name, colorKey, iconKey ->
                            viewModel.updateCategory(cat, name, colorKey, iconKey)
                        },
                        onDeleteCategory = { id ->
                            viewModel.deleteCategory(id)
                        }
                    )
                }

                composable(Routes.TRASH) {
                    TrashScreen(
                        deletedItems = deletedItems,
                        onBack = { navController.popBackStack() },
                        onRestoreSelected = { ids ->
                            viewModel.restoreDeletedItems(ids)
                        },
                        onDeleteSelectedPermanently = { ids ->
                            viewModel.permanentlyDeleteTrashItems(ids)
                        },
                        onEmptyTrash = {
                            viewModel.emptyTrash()
                        }
                    )
                }

                composable(Routes.BACKUP) {
                    BackupScreen(
                        settings = settings,
                        autoBackupSummary = autoBackupSummary,
                        pendingExternalRestore = pendingExternalRestore,
                        onRefreshSummary = { viewModel.refreshBackupSummary() },
                        onExportToUri = { uri -> viewModel.exportManualBackup(uri) },
                        onRestoreAutoBackup = { viewModel.restoreFromAutoBackup() },
                        onInspectExternalUri = { uri -> viewModel.inspectExternalBackup(uri) },
                        onConfirmExternalRestore = { viewModel.confirmExternalRestore() },
                        onDismissExternalRestore = { viewModel.dismissExternalRestore() },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            )
        }

        if (showUpdateAvailableDialog) {
            availableUpdate?.let { update ->
                UpdateAvailableDialog(
                    update = update,
                    downloadState = updateDownloadState,
                    hasInstallPermission = hasInstallPermission,
                    onStartDownload = {
                        viewModel.startUpdateDownload()
                    },
                    onCancelDownload = {
                        viewModel.cancelUpdateDownload()
                    },
                    onInstallApk = { apkFile ->
                        val granted = canRequestPackageInstallsCompat(context)
                        hasInstallPermission = granted
                        if (granted) {
                            if (!launchApkInstaller(context, apkFile)) {
                                viewModel.notifyMessage("No se pudo abrir el instalador de paquetes")
                            }
                        } else {
                            pendingInstallFile = apkFile
                            openUnknownSourcesSettings(context, installPermissionLauncher)
                        }
                    },
                    onRequestInstallPermission = {
                        pendingInstallFile =
                            (updateDownloadState as? UpdateDownloadState.ReadyToInstall)?.apkFile
                        openUnknownSourcesSettings(context, installPermissionLauncher)
                    },
                    onOpenInBrowser = { url ->
                        viewModel.dismissUpdateAvailableDialog()
                        openUrlInBrowser(context, url) {
                            viewModel.notifyMessage("No se pudo abrir el enlace de descarga")
                        }
                    },
                    onDismiss = {
                        viewModel.dismissUpdateAvailableDialog()
                    }
                )
            }
        }
    }
}

private fun canRequestPackageInstallsCompat(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

private fun openUnknownSourcesSettings(
    context: Context,
    launcher: androidx.activity.result.ActivityResultLauncher<Intent>
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
        launcher.launch(intent)
    }
}

private fun launchApkInstaller(context: Context, apkFile: File): Boolean {
    return try {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        true
    } catch (_: Exception) {
        false
    }
}

private fun openUrlInBrowser(
    context: Context,
    url: String,
    onFailure: () -> Unit
) {
    val trimmedUrl = url.trim()
    val resolvedUrl = if (
        trimmedUrl.startsWith("http://", ignoreCase = true) ||
        trimmedUrl.startsWith("https://", ignoreCase = true)
    ) {
        trimmedUrl
    } else {
        "https://github.com/stevejim553-ui/canasta/raw/main/${trimmedUrl.trimStart('/')}"
    }
    val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(resolvedUrl)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(viewIntent)
    } catch (_: Exception) {
        try {
            val chooser = Intent.createChooser(viewIntent, "Descargar actualización").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            onFailure()
        }
    }
}
