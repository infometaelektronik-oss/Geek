package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiGeneratedTuning
import com.example.data.local.DiagnosticLogEntity
import com.example.hardware.SystemDiagnosticsSnapshot
import com.example.ui.AiChatUiState
import com.example.ui.AiTuningUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAndSupportScreen(
    diagnostics: SystemDiagnosticsSnapshot,
    logs: List<DiagnosticLogEntity>,
    aiChatState: AiChatUiState,
    aiTuningState: AiTuningUiState,
    onAskAi: (String) -> Unit,
    onGenerateAiTuning: (String, String, String) -> Unit,
    onApplyAiTuning: (AiGeneratedTuning) -> Unit,
    onBuildBackupJson: suspend () -> String,
    onImportBackupUri: (Uri) -> Unit,
    onClearLogs: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var targetGame by remember { mutableStateOf("Garena Delta Force") }
    var playstyle by remember { mutableStateOf("Agresif Taktik / Orta-Uzak Mesafe") }
    var weapon by remember { mutableStateOf("CI-19 / M4A1") }
    var questionText by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onBuildBackupJson()
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(json)
                    }
                    onNotify("Destek raporu ve tum oyun profilleri JSON olarak disa aktarildi.")
                } catch (e: Exception) {
                    onNotify("Disa aktarma hatasi: ${e.localizedMessage}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBackupUri(uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Application-level AI Tuning Generator
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.primary) {
                SectionHeader(
                    title = "Uygulama Ici Yapay Zeka Profil Motoru",
                    subtitle = "Donanimda AI olmasa bile tum oyunlar icin otomatik hassasiyet & sekmeme uretir",
                    icon = Icons.Default.AutoAwesome
                )

                OutlinedTextField(
                    value = targetGame,
                    onValueChange = { targetGame = it },
                    label = { Text("Hedef Oyun (PUBG disi tum oyunlar dahil)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = weapon,
                        onValueChange = { weapon = it },
                        label = { Text("Silah / Sinif") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = playstyle,
                        onValueChange = { playstyle = it },
                        label = { Text("Oyun Tarzi") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Button(
                    onClick = { onGenerateAiTuning(targetGame, playstyle, weapon) },
                    enabled = aiTuningState !is AiTuningUiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_ai_tuning_button")
                ) {
                    if (aiTuningState is AiTuningUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("AI Profil Hesaplaniyor...")
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("AI ile Oyun & Sekmeme Ayari Uret")
                    }
                }

                when (aiTuningState) {
                    is AiTuningUiState.Ready -> {
                        val t = aiTuningState.tuning
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "${t.gameName} • ${t.weaponName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Aim: ${"%.2f".format(t.recommendedAimSensitivity)} | ADS: ${"%.2f".format(t.recommendedAdsSensitivity)} | Yoklama: ${t.recommendedPollingHz}Hz",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    "Sekmeme -> Dikey: ${"%.1f".format(t.verticalStrength)} | Yatay: ${"%.1f".format(t.horizontalDrift)} | Ilk Tepme: ${t.initialKickMs}ms",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(t.tacticalNotes, style = MaterialTheme.typography.bodyMedium)
                                FilledTonalButton(
                                    onClick = { onApplyAiTuning(t) },
                                    modifier = Modifier.testTag("apply_ai_tuning_button")
                                ) {
                                    Text("Bu Ayarlari Aktif Profile Uygula")
                                }
                            }
                        }
                    }
                    is AiTuningUiState.Error -> {
                        Text(
                            text = "AI Hatasi: ${aiTuningState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> Unit
                }
            }
        }

        // Streaming AI Diagnostic Assistant
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.secondary) {
                SectionHeader(
                    title = "AI Donanim & Sorun Giderme Asistani",
                    subtitle = "J-JCHF-68S-A-94, Mi Pad 6, HyperOS ve oyun gecikme sorunlari icin canli AI destek",
                    icon = Icons.Default.SupportAgent,
                    tint = MaterialTheme.colorScheme.secondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Delta Force fare mikro-takilma ayari",
                        "HyperOS floating bar kapanma cozumu",
                        "v1.2 1200 serisi F5 mod tavsiyesi"
                    ).forEach { preset ->
                        OutlinedButton(onClick = {
                            questionText = preset
                            onAskAi(preset)
                        }) {
                            Text(preset, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text("Sorununuzu yazin...") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onAskAi(questionText) },
                        enabled = aiChatState !is AiChatUiState.Loading && questionText.isNotBlank(),
                        modifier = Modifier.testTag("send_ai_question_button")
                    ) {
                        Icon(
                            Icons.Default.Send,
                            contentDescription = "AI asistana sor",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                when (aiChatState) {
                    is AiChatUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Gemini 3.8 Flash yaniti hazirlaniyor...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is AiChatUiState.Streaming -> {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = aiChatState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is AiChatUiState.Success -> {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = aiChatState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is AiChatUiState.Error -> {
                        Text(
                            text = "AI Yanit Hatasi: ${aiChatState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    AiChatUiState.Idle -> Unit
                }
            }
        }

        // In-App Support & Backup/Restore Center
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                SectionHeader(
                    title = "Program Ici Destek & Profil Yedekleme",
                    subtitle = "Cihaz tani ozeti, tam JSON yedekleme/geri yukleme ve hata kayitlari",
                    icon = Icons.Default.BugReport,
                    tint = MaterialTheme.colorScheme.tertiary
                )

                Text(
                    text = "Donanim: ${diagnostics.converterModel} • Yazilim: ${diagnostics.converterFirmware}\nTablet: ${diagnostics.deviceManufacturer} ${diagnostics.deviceModel} (Android ${diagnostics.androidVersion})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            exportLauncher.launch("johf_support_backup_${System.currentTimeMillis()}.json")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_support_json_button")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rapor & Yedek Disa Aktar")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_backup_json_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Yedek Geri Yukle")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tani & Olay Kayitlari (${logs.size})", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Loglari temizle")
                    }
                }
            }
        }

        items(logs, key = { it.id }) { log ->
            val timeStr = remember(log.timestamp) {
                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[${log.category}] ${log.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPill(
                            label = "$timeStr • ${log.severity}",
                            isPositive = log.severity == "OK" || log.severity == "INFO"
                        )
                    }
                    Text(
                        text = log.details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
