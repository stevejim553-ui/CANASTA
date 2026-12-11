package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupSummary
import com.example.data.backup.CanastaBackupPayload
import com.example.data.preferences.UserSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    settings: UserSettings,
    autoBackupSummary: BackupSummary?,
    pendingExternalRestore: Pair<CanastaBackupPayload, BackupSummary>?,
    onRefreshSummary: () -> Unit,
    onExportToUri: (Uri) -> Unit,
    onRestoreAutoBackup: () -> Unit,
    onInspectExternalUri: (Uri) -> Unit,
    onConfirmExternalRestore: () -> Unit,
    onDismissExternalRestore: () -> Unit,
    onBack: () -> Unit
) {
    var showConfirmAutoRestore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshSummary()
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportToUri(uri)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectExternalUri(uri)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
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
                    Text(
                        text = "Respaldo y restauración",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: Respaldo automático local
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Respaldo automático local",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Cada vez que creas, editas o borras datos en cualquier lista, categoría o papelera, la app sobrescribe automáticamente el archivo local \"${BackupManager.AUTO_BACKUP_FILENAME}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val lastTime = autoBackupSummary?.exportedAt ?: settings.lastAutoBackupAt
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (lastTime > 0L) {
                                    "Última actualización: ${formatDateTime(lastTime)}"
                                } else {
                                    "Aún sin respaldo generado"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                            if (autoBackupSummary != null) {
                                Text(
                                    text = "${autoBackupSummary.listCount} listas · ${autoBackupSummary.itemCount} artículos · ${autoBackupSummary.categoryCount} categorías · ${autoBackupSummary.deletedCount} en papelera",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showConfirmAutoRestore = true },
                        enabled = autoBackupSummary != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_auto_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Restaurar respaldo automático local")
                    }
                }
            }

            // Card 2: Copia manual en carpeta del sistema o Google Drive
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Carpeta del sistema o Google Drive",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Guarda una copia manual en Descargas, Documentos, cualquier carpeta de tu dispositivo o directamente en Google Drive, y restaura desde cualquiera de esas ubicaciones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (settings.lastManualBackupAt > 0L) {
                        Text(
                            text = "Última copia manual: ${formatDateTime(settings.lastManualBackupAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = {
                            val dateTag = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
                                .format(Date())
                            createDocumentLauncher.launch("canasta_respaldo_$dateTag.json")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_manual_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar copia en carpeta o Google Drive")
                    }

                    OutlinedButton(
                        onClick = {
                            openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_manual_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Restaurar desde carpeta o Google Drive")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showConfirmAutoRestore) {
        AlertDialog(
            onDismissRequest = { showConfirmAutoRestore = false },
            title = { Text("Restaurar respaldo automático") },
            text = {
                Text(
                    "Se reemplazarán tus listas actuales con el último archivo de respaldo automático local (${autoBackupSummary?.listCount ?: 0} listas). ¿Deseas continuar?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAutoRestore = false
                        onRestoreAutoBackup()
                    }
                ) {
                    Text("Restaurar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAutoRestore = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    pendingExternalRestore?.let { (_, summary) ->
        AlertDialog(
            onDismissRequest = onDismissExternalRestore,
            title = { Text("Confirmar restauración") },
            text = {
                Text(
                    "Respaldo del ${formatDateTime(summary.exportedAt)}\n" +
                        "Contiene ${summary.listCount} listas, ${summary.itemCount} artículos y ${summary.categoryCount} categorías.\n\n" +
                        "¿Deseas restaurar estas listas en Canasta?"
                )
            },
            confirmButton = {
                Button(onClick = onConfirmExternalRestore) {
                    Text("Restaurar ahora")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExternalRestore) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private fun formatDateTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
