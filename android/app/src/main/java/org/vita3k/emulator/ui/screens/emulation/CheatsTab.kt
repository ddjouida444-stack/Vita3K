package org.vita3k.emulator.ui.screens.emulation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.vita3k.emulator.NativeLib
import org.vita3k.emulator.data.NativeCheatEntry

@Composable
fun CheatsTab(
    titleId: String,
    onStatusMessage: (String) -> Unit
) {
    var masterEnabled by remember { mutableStateOf(false) }
    var cheatPath by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<NativeCheatEntry>>(emptyList()) }
    var expandedIndex by remember { mutableStateOf<Int?>(null) }

    fun refreshState() {
        masterEnabled = NativeLib.isCheatsMasterEnabled()
        cheatPath = NativeLib.getLoadedCheatFilePath()
        entries = NativeLib.getLoadedCheatEntries()?.toList() ?: emptyList()
    }

    LaunchedEffect(titleId) {
        refreshState()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Master switch card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable Cheats",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    val activeCount = entries.count { it.enabled }
                    Text(
                        text = if (entries.isEmpty()) {
                            "No cheat file loaded"
                        } else {
                            "$activeCount / ${entries.size} active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = masterEnabled,
                    onCheckedChange = { enabled ->
                        if (NativeLib.setCheatsMasterEnabled(enabled)) {
                            masterEnabled = enabled
                            onStatusMessage(
                                if (enabled) "Cheats enabled" else "Cheats disabled"
                            )
                        }
                    }
                )
            }
        }

        // Action buttons: Reload & Save
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val ok = NativeLib.reloadCheats()
                    expandedIndex = null
                    refreshState()
                    onStatusMessage(
                        if (ok) "Cheats reloaded (${entries.size})" else "No cheat file found for $titleId"
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reload")
            }

            FilledTonalButton(
                onClick = {
                    val ok = NativeLib.saveCheats()
                    refreshState()
                    onStatusMessage(
                        if (ok) "Saved active cheats to file" else "Failed to save cheats"
                    )
                },
                enabled = entries.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save")
            }
        }

        if (entries.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "No cheats found",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = "Place ${if (titleId.isNotBlank()) "$titleId.psv" else "<TITLE_ID>.psv"} or cheat.db in:\n$cheatPath\nThen tap Reload.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Quick toggles: All On / All Off
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        NativeLib.setAllCheatsEnabled(true)
                        refreshState()
                        onStatusMessage("All cheats turned on")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("All On")
                }
                OutlinedButton(
                    onClick = {
                        NativeLib.setAllCheatsEnabled(false)
                        refreshState()
                        onStatusMessage("All cheats turned off")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("All Off")
                }
            }

            // Individual cheats list
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { entry ->
                    val isExpanded = expandedIndex == entry.index
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedIndex = if (isExpanded) null else entry.index
                            },
                        color = if (entry.enabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name.ifBlank { "Cheat #${entry.index + 1}" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.broken) {
                                        Text(
                                            text = "Unsupported / invalid code",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else if (entry.enabledOnBoot) {
                                        Text(
                                            text = "Auto-enabled on boot (_V1)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = entry.enabled,
                                    onCheckedChange = { checked ->
                                        if (NativeLib.setCheatEnabled(entry.index, checked)) {
                                            entries = entries.map { item ->
                                                if (item.index == entry.index) {
                                                    NativeCheatEntry().apply {
                                                        index = item.index
                                                        name = item.name
                                                        enabled = checked
                                                        enabledOnBoot = item.enabledOnBoot
                                                        broken = item.broken
                                                        codePreview = item.codePreview
                                                    }
                                                } else {
                                                    item
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                            AnimatedVisibility(visible = isExpanded && entry.codePreview.isNotBlank()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = entry.codePreview,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
