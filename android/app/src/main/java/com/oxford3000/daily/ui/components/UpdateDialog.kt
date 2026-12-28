package com.oxford3000.daily.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oxford3000.daily.BuildConfig
import com.oxford3000.daily.ui.theme.ErrorRedDark
import com.oxford3000.daily.ui.theme.ErrorRedLight
import com.oxford3000.daily.ui.theme.ErrorRedSoftDark
import com.oxford3000.daily.ui.theme.ErrorRedSoftLight
import com.oxford3000.daily.ui.theme.SuccessGreenDark
import com.oxford3000.daily.ui.theme.SuccessGreenLight
import com.oxford3000.daily.ui.theme.SuccessGreenSoftDark
import com.oxford3000.daily.ui.theme.SuccessGreenSoftLight
import com.oxford3000.daily.update.RemoteUpdateInfo
import com.oxford3000.daily.update.UpdateCheckState

@Composable
fun UpdateDialog(
    initialUrl: String,
    updateState: UpdateCheckState,
    onDismiss: () -> Unit,
    onCheckUpdate: (String) -> Unit,
    onDownloadAndInstall: (RemoteUpdateInfo) -> Unit,
    onLaunchInstall: (String) -> Unit
) {
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    val isDark = isSystemInDarkTheme()
    val successColor = if (isDark) SuccessGreenDark else SuccessGreenLight
    val successSoft = if (isDark) SuccessGreenSoftDark else SuccessGreenSoftLight
    val errorColor = if (isDark) ErrorRedDark else ErrorRedLight
    val errorSoft = if (isDark) ErrorRedSoftDark else ErrorRedSoftLight

    val isBusy = updateState is UpdateCheckState.Checking || updateState is UpdateCheckState.Downloading

    BackHandler(enabled = !isBusy) {
        onDismiss()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Scrim behind the modal card so tapping outside dismisses without merging card semantics
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isBusy
                ) { onDismiss() }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .pointerInput(Unit) { detectTapGestures {} },
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Uygulama Güncelleme",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Mevcut Sürüm: v${BuildConfig.VERSION_NAME} (Kod: ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("update_current_version")
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Güncelleme kaynağı (update.json bağlantısı veya GitHub kullanıcı/depo adı):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    enabled = !isBusy,
                    singleLine = true,
                    placeholder = { Text("kullanici/repo veya https://.../update.json") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_url_input")
                )

                Spacer(Modifier.height(12.dp))

                when (updateState) {
                    UpdateCheckState.Idle -> {
                        Text(
                            text = "Yeni sürümleri internetten kontrol edip doğrudan uygulama içinden indirerek kurabilirsiniz. İlerlemeniz silinmez.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    UpdateCheckState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Güncellemeler kontrol ediliyor...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    is UpdateCheckState.UpToDate -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = successSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, successColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = successColor)
                                Text(
                                    text = "Uygulamanız güncel (v${updateState.currentVersionName}).",
                                    color = successColor,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    is UpdateCheckState.Available -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Yeni sürüm bulundu: v${updateState.info.versionName}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (updateState.info.releaseNotes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = updateState.info.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { onDownloadAndInstall(updateState.info) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("İndir ve Kur")
                                }
                            }
                        }
                    }

                    is UpdateCheckState.Downloading -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "v${updateState.info.versionName} indiriliyor... %${updateState.progressPercent}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { updateState.progressPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }

                    is UpdateCheckState.ReadyToInstall -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = successSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, successColor)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "v${updateState.info.versionName} indirildi ve kuruluma hazır.",
                                    color = successColor,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onLaunchInstall(updateState.filePath) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Kurulumu Başlat")
                                }
                            }
                        }
                    }

                    is UpdateCheckState.Error -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = errorSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, errorColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = errorColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = updateState.message,
                                    color = errorColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy
                    ) {
                        Text("Kapat")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onCheckUpdate(urlInput) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("update_check_btn")
                    ) {
                        Text("Güncellemeyi Kontrol Et")
                    }
                }
            }
        }
    }
    }
}
