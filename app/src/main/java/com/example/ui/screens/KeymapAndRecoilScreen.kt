package com.example.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.GameProfileEntity
import com.example.data.local.KeyMappingEntity
import com.example.data.local.RecoilProfileEntity
import com.example.hardware.RecoilEngine
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeymapAndRecoilScreen(
    profiles: List<GameProfileEntity>,
    activeProfileId: Long,
    mappings: List<KeyMappingEntity>,
    recoils: List<RecoilProfileEntity>,
    onSelectProfile: (GameProfileEntity) -> Unit,
    onCreateProfile: (String, String, String, Float, Float, Int) -> Unit,
    onUpdateProfile: (GameProfileEntity) -> Unit,
    onUpdateMapping: (KeyMappingEntity) -> Unit,
    onAddMapping: (Long, Int, String, String, String) -> Unit,
    onDeleteMapping: (Long) -> Unit,
    onResetMappings: (Long) -> Unit,
    onUpdateRecoil: (RecoilProfileEntity) -> Unit,
    onAddRecoil: (Long, String, Float, Float) -> Unit,
    onDeleteRecoil: (Long) -> Unit
) {
    val activeProfile = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
    var selectedMappingId by remember { mutableStateOf<Long?>(null) }
    var selectedRecoilId by remember { mutableStateOf<Long?>(null) }
    var showNewGameDialog by remember { mutableStateOf(false) }
    var showAddKeyDialog by remember { mutableStateOf(false) }
    var showAddWeaponDialog by remember { mutableStateOf(false) }
    var selectedScopeFactor by remember { mutableFloatStateOf(1.0f) }
    var simCrouch by remember { mutableStateOf(false) }

    val selectedMapping = mappings.firstOrNull { it.id == selectedMappingId }
    val activeRecoil = recoils.firstOrNull { it.id == selectedRecoilId } ?: recoils.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Multi-game selector card
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.primary) {
                SectionHeader(
                    title = "Coklu Oyun Profili & Delta Force",
                    subtitle = "PUBG sinirini asan coklu oyun ve Xiaomi Mi Pad 6 16:10 harita yonetimi",
                    icon = Icons.Default.Gamepad
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.forEach { profile ->
                        FilterChip(
                            selected = profile.id == activeProfile?.id,
                            onClick = { onSelectProfile(profile) },
                            label = { Text(profile.gameName) },
                            modifier = Modifier.testTag("profile_chip_${profile.id}")
                        )
                    }
                    OutlinedButton(
                        onClick = { showNewGameDialog = true },
                        modifier = Modifier.testTag("add_game_profile_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Yeni Oyun")
                    }
                }

                if (activeProfile != null) {
                    Text(
                        text = activeProfile.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Genel Fare Hassasiyeti: ${"%.2f".format(activeProfile.aimSensitivity)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = activeProfile.aimSensitivity,
                                onValueChange = {
                                    onUpdateProfile(activeProfile.copy(aimSensitivity = it))
                                },
                                valueRange = 0.4f..3.0f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "ADS Durbun Hassasiyeti: ${"%.2f".format(activeProfile.adsSensitivity)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = activeProfile.adsSensitivity,
                                onValueChange = {
                                    onUpdateProfile(activeProfile.copy(adsSensitivity = it))
                                },
                                valueRange = 0.3f..2.2f
                            )
                        }
                    }
                }
            }
        }

        // Interactive 16:10 Keymap Canvas
        if (activeProfile != null) {
            item {
                TacticalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(
                            title = "${activeProfile.gameName} Tus Haritasi",
                            subtitle = "Dugmeleri surukleyip birakin • Dokunup tus/mod duzenleyin",
                            icon = Icons.Default.CenterFocusStrong
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAddKeyDialog = true },
                            modifier = Modifier.testTag("add_key_node_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tus Ekle")
                        }
                        OutlinedButton(
                            onClick = { onResetMappings(activeProfile.id) },
                            modifier = Modifier.testTag("reset_keymap_button")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delta Force Sablonu")
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(Color(0xFF08101D))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                    ) {
                        val density = LocalDensity.current
                        val widthPx = with(density) { maxWidth.toPx() }
                        val heightPx = with(density) { maxHeight.toPx() }

                        // Tactical grid background
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stepX = size.width / 8f
                            val stepY = size.height / 5f
                            for (i in 1 until 8) {
                                drawLine(
                                    color = Color(0x2200E5FF),
                                    start = Offset(i * stepX, 0f),
                                    end = Offset(i * stepX, size.height),
                                    strokeWidth = 1f
                                )
                            }
                            for (j in 1 until 5) {
                                drawLine(
                                    color = Color(0x2200E5FF),
                                    start = Offset(0f, j * stepY),
                                    end = Offset(size.width, j * stepY),
                                    strokeWidth = 1f
                                )
                            }
                        }

                        Text(
                            text = "XIAOMI MI PAD 6 (16:10) CANLI TUŞ SAHNESİ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        )

                        mappings.forEach { node ->
                            val nodeDiameterDp = (node.radiusDp * 1.5f).coerceIn(48f, 76f).dp
                            val nodeSizePx = with(density) { nodeDiameterDp.toPx() }
                            val isSelected = selectedMapping?.id == node.id
                            val nodeColor = when (node.triggerMode) {
                                "MOUSE_AIM" -> MaterialTheme.colorScheme.secondary
                                "JOYSTICK_WASD" -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }

                            var dragX by remember(node.id, node.normX) { mutableFloatStateOf(node.normX) }
                            var dragY by remember(node.id, node.normY) { mutableFloatStateOf(node.normY) }

                            val offsetX = (dragX * widthPx - nodeSizePx / 2f).roundToInt()
                            val offsetY = (dragY * heightPx - nodeSizePx / 2f).roundToInt()

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(offsetX, offsetY) }
                                    .size(nodeDiameterDp)
                                    .clip(CircleShape)
                                    .background(nodeColor.copy(alpha = if (isSelected) 0.36f else 0.20f))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.5.dp,
                                        color = if (isSelected) Color.White else nodeColor,
                                        shape = CircleShape
                                    )
                                    .pointerInput(node.id, widthPx, heightPx) {
                                        detectDragGestures(
                                            onDragEnd = {
                                                onUpdateMapping(node.copy(normX = dragX, normY = dragY))
                                            }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            dragX = (dragX + dragAmount.x / widthPx).coerceIn(0.04f, 0.96f)
                                            dragY = (dragY + dragAmount.y / heightPx).coerceIn(0.05f, 0.95f)
                                        }
                                    }
                                    .clickable { selectedMappingId = node.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = node.keyLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (selectedMapping != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Secili Tus: ${selectedMapping.keyLabel} • ${selectedMapping.actionName}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    IconButton(
                                        onClick = {
                                            onDeleteMapping(selectedMapping.id)
                                            selectedMappingId = null
                                        },
                                        modifier = Modifier.testTag("delete_selected_key_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Tusu sil",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Text(
                                    text = "Normalize Konum: (${"%.3f".format(selectedMapping.normX)}, ${"%.3f".format(selectedMapping.normY)}) • Mod: ${selectedMapping.triggerMode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("TAP", "HOLD", "JOYSTICK_WASD", "MOUSE_AIM").forEach { mode ->
                                        FilterChip(
                                            selected = selectedMapping.triggerMode == mode,
                                            onClick = {
                                                onUpdateMapping(selectedMapping.copy(triggerMode = mode))
                                            },
                                            label = { Text(mode) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Application-level No-Recoil (Sekmeme) Curve Studio
        if (activeProfile != null) {
            item {
                TacticalCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    SectionHeader(
                        title = "Sekmeme (No-Recoil) Egri Motoru",
                        subtitle = "Donanimda AI olmasa da her oyunda calisan cok kademeli telafi egrisi",
                        icon = Icons.Default.Tune,
                        tint = MaterialTheme.colorScheme.secondary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recoils.forEach { recoil ->
                            FilterChip(
                                selected = recoil.id == activeRecoil?.id,
                                onClick = { selectedRecoilId = recoil.id },
                                label = { Text(recoil.weaponName) }
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddWeaponDialog = true },
                            modifier = Modifier.testTag("add_recoil_weapon_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Silah Ekle")
                        }
                    }

                    if (activeRecoil != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = if (activeRecoil.isEnabled) "Silah Telafisi: ACIK" else "Silah Telafisi: KAPALI",
                                isPositive = activeRecoil.isEnabled
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = activeRecoil.isEnabled,
                                    onCheckedChange = { onUpdateRecoil(activeRecoil.copy(isEnabled = it)) },
                                    modifier = Modifier.testTag("weapon_recoil_switch")
                                )
                                IconButton(
                                    onClick = {
                                        onDeleteRecoil(activeRecoil.id)
                                        selectedRecoilId = null
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Silahi sil",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Text(
                            "Dikey Cekis Gucu: ${"%.1f".format(activeRecoil.verticalStrength)} | Yatay Duzeltme: ${"%.1f".format(activeRecoil.horizontalDrift)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Slider(
                            value = activeRecoil.verticalStrength,
                            onValueChange = { onUpdateRecoil(activeRecoil.copy(verticalStrength = it)) },
                            valueRange = 0.5f..16.0f
                        )
                        Slider(
                            value = activeRecoil.horizontalDrift,
                            onValueChange = { onUpdateRecoil(activeRecoil.copy(horizontalDrift = it)) },
                            valueRange = -5.0f..5.0f
                        )
                        Text(
                            "Ilk Atis Tepme Suresi: ${activeRecoil.initialKickMs} ms | Ornekleme Periyodu: ${activeRecoil.tickIntervalMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = activeRecoil.initialKickMs.toFloat(),
                            onValueChange = { onUpdateRecoil(activeRecoil.copy(initialKickMs = it.roundToInt())) },
                            valueRange = 40f..300f
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            listOf(
                                "1x" to activeRecoil.scope1x,
                                "2x" to activeRecoil.scope2x,
                                "4x" to activeRecoil.scope4x,
                                "6x" to activeRecoil.scope6x
                            ).forEach { (label, factor) ->
                                FilterChip(
                                    selected = selectedScopeFactor == factor,
                                    onClick = { selectedScopeFactor = factor },
                                    label = { Text("$label (${"%.2f".format(factor)})") }
                                )
                            }
                            FilterChip(
                                selected = simCrouch,
                                onClick = { simCrouch = !simCrouch },
                                label = { Text("Comelme (${"%.2f".format(activeRecoil.crouchMultiplier)}x)") }
                            )
                        }

                        // Live Recoil Trajectory Canvas
                        val trajectory = remember(activeRecoil, selectedScopeFactor, simCrouch) {
                            RecoilEngine.simulateBurstTrajectory(
                                profile = activeRecoil,
                                scopeFactor = selectedScopeFactor,
                                isCrouching = simCrouch
                            )
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(Color(0xFF070F1B))
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                        ) {
                            val centerX = size.width / 2f
                            val topY = 22f
                            val maxY = (trajectory.lastOrNull()?.cumulativeY ?: 10f).coerceAtLeast(10f)
                            val scaleY = (size.height - 44f) / maxY
                            val scaleX = 2.2f

                            // Crosshair center
                            drawLine(
                                color = Color(0x44FFFFFF),
                                start = Offset(centerX - 24f, topY),
                                end = Offset(centerX + 24f, topY),
                                strokeWidth = 1.5f
                            )
                            drawLine(
                                color = Color(0x44FFFFFF),
                                start = Offset(centerX, topY - 12f),
                                end = Offset(centerX, size.height - 12f),
                                strokeWidth = 1.5f
                            )

                            val path = Path()
                            trajectory.forEachIndexed { idx, pt ->
                                val x = centerX + pt.cumulativeX * scaleX
                                val y = topY + pt.cumulativeY * scaleY
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFFFFB300),
                                style = Stroke(width = 4f, cap = StrokeCap.Round)
                            )
                            trajectory.filterIndexed { i, _ -> i % 6 == 0 }.forEach { pt ->
                                drawCircle(
                                    color = Color(0xFF00E5FF),
                                    radius = 4.5f,
                                    center = Offset(centerX + pt.cumulativeX * scaleX, topY + pt.cumulativeY * scaleY)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewGameDialog) {
        var gameName by remember { mutableStateOf("") }
        var pkgName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewGameDialog = false },
            title = { Text("Yeni Oyun Profili Olustur") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gameName,
                        onValueChange = { gameName = it },
                        label = { Text("Oyun Adi (orn. Valorant Mobile)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pkgName,
                        onValueChange = { pkgName = it },
                        label = { Text("Paket Adi (opsiyonel)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (gameName.isNotBlank()) {
                            onCreateProfile(gameName, pkgName, "Mobil FPS", 1.4f, 0.88f, 500)
                            showNewGameDialog = false
                        }
                    }
                ) { Text("Olustur") }
            },
            dismissButton = {
                TextButton(onClick = { showNewGameDialog = false }) { Text("Iptal") }
            }
        )
    }

    if (showAddKeyDialog && activeProfile != null) {
        var keyLabel by remember { mutableStateOf("T") }
        var actionName by remember { mutableStateOf("Ozel Komut") }
        var triggerMode by remember { mutableStateOf("TAP") }
        AlertDialog(
            onDismissRequest = { showAddKeyDialog = false },
            title = { Text("Haritaya Yeni Tus Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = keyLabel,
                        onValueChange = { keyLabel = it },
                        label = { Text("Tus Etiketi (orn. B, F1, X)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = actionName,
                        onValueChange = { actionName = it },
                        label = { Text("Gorev Adi") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("TAP", "HOLD").forEach { m ->
                            FilterChip(
                                selected = triggerMode == m,
                                onClick = { triggerMode = m },
                                label = { Text(m) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (keyLabel.isNotBlank()) {
                            val code = KeyEvent.keyCodeFromString("KEYCODE_${keyLabel.trim().uppercase()}")
                                .let { if (it == KeyEvent.KEYCODE_UNKNOWN) KeyEvent.KEYCODE_SPACE else it }
                            onAddMapping(activeProfile.id, code, keyLabel.trim(), actionName.trim(), triggerMode)
                            showAddKeyDialog = false
                        }
                    }
                ) { Text("Ekle") }
            },
            dismissButton = {
                TextButton(onClick = { showAddKeyDialog = false }) { Text("Iptal") }
            }
        )
    }

    if (showAddWeaponDialog && activeProfile != null) {
        var weaponName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddWeaponDialog = false },
            title = { Text("Yeni Silah Sekmeme Profili") },
            text = {
                OutlinedTextField(
                    value = weaponName,
                    onValueChange = { weaponName = it },
                    label = { Text("Silah Adi (orn. AKM / SCAR-H)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (weaponName.isNotBlank()) {
                            onAddRecoil(activeProfile.id, weaponName, 6.2f, 0.2f)
                            showAddWeaponDialog = false
                        }
                    }
                ) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { showAddWeaponDialog = false }) { Text("Iptal") }
            }
        )
    }
}
