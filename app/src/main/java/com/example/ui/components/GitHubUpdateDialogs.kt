package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.update.AppUpdateInfo
import com.example.ui.UpdateDownloadState
import java.io.File
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    downloadState: UpdateDownloadState,
    hasInstallPermission: Boolean,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    onRequestInstallPermission: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDownloading = downloadState is UpdateDownloadState.Downloading

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        icon = {
            Icon(
                imageVector = when (downloadState) {
                    is UpdateDownloadState.Error -> Icons.Rounded.ErrorOutline
                    is UpdateDownloadState.ReadyToInstall ->
                        if (hasInstallPermission) Icons.Rounded.CheckCircle else Icons.Rounded.Security
                    else -> Icons.Rounded.SystemUpdate
                },
                contentDescription = null,
                tint = when (downloadState) {
                    is UpdateDownloadState.Error -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
            )
        },
        title = {
            Text(
                text = when (downloadState) {
                    is UpdateDownloadState.Downloading -> "Descargando actualización"
                    is UpdateDownloadState.ReadyToInstall ->
                        if (hasInstallPermission) "Listo para instalar" else "Permiso necesario"
                    is UpdateDownloadState.Error -> "Error en la descarga"
                    UpdateDownloadState.Idle -> "Actualización disponible"
                },
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Nueva versión: ${update.releaseTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Versión instalada: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!update.apkFileName.isNullOrBlank()) {
                            val sizeMb = update.apkSizeBytes?.takeIf { it > 0L }?.let {
                                String.format(Locale.getDefault(), " (%.1f MB)", it / (1024.0 * 1024.0))
                            } ?: ""
                            Text(
                                text = "Archivo: ${update.apkFileName}$sizeMb",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                when (downloadState) {
                    UpdateDownloadState.Idle -> {
                        if (update.notes.isNotBlank()) {
                            Text(
                                text = "Novedades:",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = update.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UpdateDownloadState.Downloading -> {
                        val downloadedMb = downloadState.bytesDownloaded / (1024.0 * 1024.0)
                        if (downloadState.totalBytes > 0L) {
                            val totalMb = downloadState.totalBytes / (1024.0 * 1024.0)
                            val progress = (downloadState.bytesDownloaded.toFloat() / downloadState.totalBytes.toFloat())
                                .coerceIn(0f, 1f)
                            val percent = (progress * 100).toInt()
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    "Descargando: %.1f MB / %.1f MB (%d%%)",
                                    downloadedMb,
                                    totalMb,
                                    percent
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    "Descargando: %.1f MB…",
                                    downloadedMb
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        Text(
                            text = if (hasInstallPermission) {
                                "El paquete se descargó correctamente. Toca «Instalar» si el cuadro del sistema no se abrió automáticamente."
                            } else {
                                "El paquete ya se descargó. Para instalar actualizaciones directamente desde Canasta, activa «Permitir desde esta fuente» en Ajustes y vuelve atrás."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is UpdateDownloadState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                UpdateDownloadState.Idle -> {
                    Button(
                        onClick = onStartDownload,
                        modifier = Modifier.testTag("download_update_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Descargar")
                    }
                }

                is UpdateDownloadState.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.testTag("cancel_download_button")
                    ) {
                        Text("Cancelar")
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    if (hasInstallPermission) {
                        Button(
                            onClick = { onInstallApk(downloadState.apkFile) },
                            modifier = Modifier.testTag("install_update_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Instalar")
                        }
                    } else {
                        Button(
                            onClick = onRequestInstallPermission,
                            modifier = Modifier.testTag("grant_install_permission_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Permitir e instalar")
                        }
                    }
                }

                is UpdateDownloadState.Error -> {
                    Button(
                        onClick = onStartDownload,
                        modifier = Modifier.testTag("retry_download_button")
                    ) {
                        Text("Reintentar")
                    }
                }
            }
        },
        dismissButton = {
            when (downloadState) {
                is UpdateDownloadState.Downloading -> Unit
                is UpdateDownloadState.Error -> {
                    TextButton(onClick = { onOpenInBrowser(update.downloadUrl) }) {
                        Text("Navegador")
                    }
                }
                is UpdateDownloadState.ReadyToInstall -> {
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar")
                    }
                }
                UpdateDownloadState.Idle -> {
                    TextButton(onClick = onDismiss) {
                        Text("Más tarde")
                    }
                }
            }
        }
    )
}
