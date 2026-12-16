package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.DateUtils
import com.example.model.ShopThemeId
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel
import java.io.File
import java.io.FileOutputStream

@Composable
fun ActivityLogScreen(state: ShopUiState) {
    var search by remember { mutableStateOf("") }
    var actionFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(state.activityLogs, search, actionFilter) {
        val q = search.trim().lowercase()
        state.activityLogs.filter { l ->
            val matchA = actionFilter == "ALL" || l.action == actionFilter
            val matchQ = q.isBlank() ||
                l.title.lowercase().contains(q) ||
                l.module.lowercase().contains(q) ||
                l.actorName.lowercase().contains(q)
            matchA && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SearchFieldRow(query = search, onQueryChange = { search = it }, placeholder = "Filter logs by staff, module, item…")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "ADD", "EDIT", "DELETE").forEach { a ->
                    FilterChip(selected = actionFilter == a, onClick = { actionFilter = a }, label = { Text(a) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyModuleCard(
                    title = "No Activity Recorded",
                    subtitle = "All owner and staff additions, edits, and deletions appear here in real time.",
                    icon = Icons.Default.History
                )
            }
        } else {
            items(filtered, key = { it.id }) { log ->
                val tint = when (log.action) {
                    "ADD" -> ShopColors.EmeraldIn
                    "DELETE" -> ShopColors.CrimsonOut
                    else -> MaterialTheme.colorScheme.primary
                }
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(text = log.action, color = tint)
                                StatusPill(text = log.module, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text("${log.actorName} (${log.actorRole})", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(log.title, style = MaterialTheme.typography.titleSmall)
                        if (log.detail.isNotBlank()) Text(log.detail, style = MaterialTheme.typography.bodySmall)
                        if (log.changes.isNotEmpty()) {
                            Text(log.changes.joinToString(" • "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: ShopUiState,
    viewModel: ShopViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val settings = state.meta.settings
    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var tagline by remember(settings.shopTagline) { mutableStateOf(settings.shopTagline) }
    var upiId by remember(settings.upiPrefs.upiId) { mutableStateOf(settings.upiPrefs.upiId) }
    var upiName by remember(settings.upiPrefs.upiName) { mutableStateOf(settings.upiPrefs.upiName) }
    var fontScale by remember(settings.fontScale) { mutableFloatStateOf(settings.fontScale) }
    var clockLabel by remember(settings.clockPrefs.customLabel) { mutableStateOf(settings.clockPrefs.customLabel) }

    var showPinSetup by remember { mutableStateOf(false) }
    var showRecycleBin by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { raw ->
                viewModel.restoreFromBackupJson(raw, merge = true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Account & Role", style = MaterialTheme.typography.titleMedium)
                    Text("${state.role.actorName} (${state.role.actorEmail})", style = MaterialTheme.typography.bodyMedium)
                    StatusPill(
                        text = if (state.role.isOwner) "OWNER (FULL ACCESS)" else "STAFF (${state.role.accessMode})",
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Themes & Display", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShopThemeId.entries.forEach { t ->
                            FilterChip(
                                selected = settings.themeId.equals(t.id, ignoreCase = true),
                                onClick = { viewModel.updateSettings(settings.copy(themeId = t.id)) },
                                label = { Text(t.label) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Material You Dynamic Color (Android 12+)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.useDynamicColor,
                            onCheckedChange = { viewModel.updateSettings(settings.copy(useDynamicColor = it)) }
                        )
                    }
                    Text("Display Font Scale: ${String.format("%.2fx", fontScale)}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = fontScale,
                        onValueChange = { fontScale = it },
                        onValueChangeFinished = { viewModel.updateSettings(settings.copy(fontScale = fontScale)) },
                        valueRange = 0.85f..1.20f
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Clock Widget Customization", style = MaterialTheme.typography.titleMedium)
                    val cp = settings.clockPrefs
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Clock on Home")
                        Switch(checked = cp.hideClock, onCheckedChange = { viewModel.updateSettings(settings.copy(clockPrefs = cp.copy(hideClock = it))) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Analog Dial")
                        Switch(checked = cp.showAnalog, onCheckedChange = { viewModel.updateSettings(settings.copy(clockPrefs = cp.copy(showAnalog = it))) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("24-Hour Digital Clock")
                        Switch(checked = cp.use24Hour, onCheckedChange = { viewModel.updateSettings(settings.copy(clockPrefs = cp.copy(use24Hour = it))) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GLASS", "NEON", "MINIMAL").forEach { st ->
                            FilterChip(
                                selected = cp.style == st,
                                onClick = { viewModel.updateSettings(settings.copy(clockPrefs = cp.copy(style = st))) },
                                label = { Text(st) }
                            )
                        }
                    }
                    OutlinedTextField(value = clockLabel, onValueChange = { clockLabel = it }, label = { Text("Clock Header Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shop Brand & UPI Settings", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Dashboard Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI VPA ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = upiName, onValueChange = { upiName = it }, label = { Text("UPI Payee Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.updateSettings(
                                settings.copy(
                                    shopName = shopName.trim().ifBlank { "Sumaiya Telecom" },
                                    shopTagline = tagline.trim(),
                                    upiPrefs = settings.upiPrefs.copy(upiId = upiId.trim(), upiName = upiName.trim()),
                                    clockPrefs = settings.clockPrefs.copy(customLabel = clockLabel.trim())
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_shop_settings_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Shop & UPI Settings")
                    }
                }
            }
        }

        if (state.role.isOwner) {
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Security, Backup & Recycle Bin", style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showPinSetup = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (settings.pinLockEnabled) "Change PIN" else "Set Owner PIN")
                            }
                            if (settings.pinLockEnabled) {
                                OutlinedButton(onClick = { viewModel.disableOwnerPin() }, modifier = Modifier.height(48.dp)) { Text("Disable") }
                            }
                        }

                        OutlinedButton(
                            onClick = { showRecycleBin = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.RestoreFromTrash, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open Recycle Bin (${state.recycleBin.size})")
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val json = viewModel.exportBackupJson()
                                    val dir = File(context.cacheDir, "reports").apply { mkdirs() }
                                    val file = File(dir, "sumaiya_backup_${DateUtils.today()}.json")
                                    FileOutputStream(file).use { it.write(json.toByteArray()) }
                                    ShareAndDialHelper.shareFile(context, file, "application/json", "Export Sumaiya Telecom Backup JSON")
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export JSON")
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Merge JSON")
                            }
                        }
                        if (state.undoRestoreBackup != null) {
                            Button(onClick = { viewModel.undoLastRestore() }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Icon(Icons.Default.Undo, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Undo Last Backup Restore")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinSetup) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSetup = false },
            title = { Text("Configure Owner PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("Enter 4–6 Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setOwnerPin(newPin)
                        showPinSetup = false
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinSetup = false }, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
        )
    }

    if (showRecycleBin) {
        AlertDialog(
            onDismissRequest = { showRecycleBin = false },
            title = { Text("Recycle Bin (${state.recycleBin.size})") },
            text = {
                if (state.recycleBin.isEmpty()) {
                    Text("Recycle Bin is empty.")
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.recycleBin, key = { it.id }) { item ->
                            Card(shape = RoundedCornerShape(12.dp)) {
                                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                                        Text("${item.module} • ${item.subtitle}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { viewModel.restoreFromRecycleBin(item) }) {
                                        Icon(Icons.Default.RestoreFromTrash, contentDescription = "Restore item", tint = ShopColors.EmeraldIn)
                                    }
                                    IconButton(onClick = { viewModel.purgeRecycleBinItem(item) }) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = "Purge forever", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showRecycleBin = false }, modifier = Modifier.height(48.dp)) { Text("Close") } }
        )
    }
}
