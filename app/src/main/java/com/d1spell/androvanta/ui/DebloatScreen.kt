package com.d1spell.androvanta.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.d1spell.androvanta.R
import com.d1spell.androvanta.core.DebloatCandidate
import com.d1spell.androvanta.core.DebloatDeviceProfile
import com.d1spell.androvanta.core.DebloatCandidateReason
import com.d1spell.androvanta.core.DebloatPlanner
import com.d1spell.androvanta.core.DebloatPreset
import com.d1spell.androvanta.core.InstalledApp

@Composable
fun DebloatScreen(
    modifier: Modifier = Modifier,
    apps: List<InstalledApp>,
    isScanning: Boolean,
    privileged: Boolean,
    supportedDevice: Boolean,
    isBusy: Boolean,
    disabledByAndroVanta: Set<String>,
    onRefresh: () -> Unit,
    onApply: (List<InstalledApp>) -> Unit,
    onRestore: () -> Unit
) {
    var selectedPresetName by rememberSaveable { mutableStateOf<String?>(null) }
    var includeGoogle by rememberSaveable { mutableStateOf(false) }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showReview by rememberSaveable { mutableStateOf(false) }
    var showRestoreConfirm by rememberSaveable { mutableStateOf(false) }

    val selectedPreset = DebloatPreset.entries.firstOrNull { it.name == selectedPresetName }
    val candidates = remember(apps, selectedPreset, includeGoogle) {
        selectedPreset?.let { DebloatPlanner.candidates(apps, it, includeGoogle) }.orEmpty()
    }
    LaunchedEffect(apps, selectedPreset, includeGoogle) {
        selectedPackages = candidates.filter { it.selectedByDefault }.map { it.app.packageName }.toSet()
    }

    val selectedApps = remember(candidates, selectedPackages) {
        candidates.filter { it.selectable && it.app.packageName in selectedPackages }.map { it.app }
    }

    Column(modifier.fillMaxSize()) {
        if (selectedPreset == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(stringResource(R.string.debloat_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.debloat_intro),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!supportedDevice) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.debloat_unsupported_device, DebloatDeviceProfile.DISPLAY_NAME),
                                Modifier.padding(14.dp),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isScanning) CircularProgressIndicator()
                        TextButton(onClick = onRefresh, enabled = !isScanning) {
                            Text(stringResource(R.string.refresh_inventory))
                        }
                    }
                }

                if (!privileged) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(stringResource(R.string.debloat_access_required), fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.debloat_access_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (disabledByAndroVanta.isNotEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.debloat_restore_title), fontWeight = FontWeight.SemiBold)
                                Text(
                                    stringResource(R.string.debloat_restore_count, disabledByAndroVanta.size),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { showRestoreConfirm = true },
                                    enabled = privileged && !isBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(stringResource(R.string.debloat_restore_button)) }
                            }
                        }
                    }
                }

                item {
                    Text(stringResource(R.string.debloat_presets_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                items(DebloatPreset.entries) { preset ->
                    val count = remember(apps, preset) {
                        DebloatPlanner.candidates(apps, preset, preset.includeGoogleByDefault)
                            .count { it.selectedByDefault }
                    }
                    PresetCard(
                        preset = preset,
                        selectedCount = count,
                        enabled = supportedDevice && !isScanning && !isBusy,
                        onClick = {
                            includeGoogle = preset.includeGoogleByDefault
                            selectedPackages = emptySet()
                            selectedPresetName = preset.name
                        }
                    )
                }
                item {
                    Text(stringResource(R.string.debloat_safety_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { selectedPresetName = null }) {
                        Text(stringResource(R.string.debloat_back_to_presets))
                    }
                    Text(
                        stringResource(presetTitle(selectedPreset)),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(stringResource(presetDescription(selectedPreset)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.debloat_include_google), fontWeight = FontWeight.Medium)
                            Text(stringResource(R.string.debloat_include_google_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = includeGoogle,
                            onCheckedChange = { includeGoogle = it },
                            enabled = !isBusy
                        )
                    }
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.debloat_selected_count, selectedApps.size),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { onRefresh() }, enabled = !isScanning && !isBusy) {
                            Text(stringResource(R.string.refresh_inventory))
                        }
                    }
                    if (!privileged) {
                        Text(stringResource(R.string.debloat_access_required), color = MaterialTheme.colorScheme.error)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (candidates.isEmpty()) {
                        item { Text(stringResource(R.string.debloat_no_candidates), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(candidates, key = { it.app.packageName }) { candidate ->
                        CandidateRow(
                            candidate = candidate,
                            checked = candidate.app.packageName in selectedPackages,
                            enabled = privileged && !isBusy && candidate.selectable,
                            onCheckedChange = { checked ->
                                selectedPackages = if (checked) {
                                    selectedPackages + candidate.app.packageName
                                } else {
                                    selectedPackages - candidate.app.packageName
                                }
                            }
                        )
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.debloat_review_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = { showReview = true },
                            enabled = privileged && !isBusy && selectedApps.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.debloat_review_apply, selectedApps.size))
                        }
                    }
                }
            }
        }
    }

    if (showReview) {
        AlertDialog(
            onDismissRequest = { showReview = false },
            title = { Text(stringResource(R.string.debloat_review_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.debloat_review_description, selectedApps.size))
                    selectedApps.take(12).forEach { app ->
                        Text("• ${app.label} — ${app.packageName}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (selectedApps.size > 12) {
                        Text(stringResource(R.string.debloat_review_more, selectedApps.size - 12), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showReview = false
                    onApply(selectedApps)
                    selectedPresetName = null
                }, enabled = !isBusy) {
                    Text(stringResource(R.string.debloat_confirm_disable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReview = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text(stringResource(R.string.debloat_restore_confirm_title)) },
            text = { Text(stringResource(R.string.debloat_restore_confirm_description, disabledByAndroVanta.size)) },
            confirmButton = {
                TextButton(onClick = { showRestoreConfirm = false; onRestore() }, enabled = !isBusy) {
                    Text(stringResource(R.string.debloat_restore_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun PresetCard(
    preset: DebloatPreset,
    selectedCount: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(presetTitle(preset)), fontWeight = FontWeight.SemiBold)
                Text(stringResource(presetDescription(preset)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.debloat_preset_count, selectedCount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: DebloatCandidate,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(candidate.app.label, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(candidate.app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = {}, enabled = false, label = {
                        Text(stringResource(removalClassResource(candidate.removalCode)))
                    })
                    candidate.reason?.let { reason ->
                        Text(
                            stringResource(candidateReasonResource(reason)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun presetTitle(preset: DebloatPreset): Int = when (preset) {
    DebloatPreset.MINIMAL -> R.string.debloat_preset_minimal
    DebloatPreset.BALANCED -> R.string.debloat_preset_balanced
    DebloatPreset.AGGRESSIVE -> R.string.debloat_preset_aggressive
    DebloatPreset.CUSTOM -> R.string.debloat_preset_custom
}

private fun presetDescription(preset: DebloatPreset): Int = when (preset) {
    DebloatPreset.MINIMAL -> R.string.debloat_preset_minimal_description
    DebloatPreset.BALANCED -> R.string.debloat_preset_balanced_description
    DebloatPreset.AGGRESSIVE -> R.string.debloat_preset_aggressive_description
    DebloatPreset.CUSTOM -> R.string.debloat_preset_custom_description
}

private fun removalClassResource(code: String): Int = when (code) {
    "r" -> R.string.uad_recommended
    "a" -> R.string.uad_advanced
    "e" -> R.string.uad_expert
    else -> R.string.uad_unclassified
}

private fun candidateReasonResource(reason: DebloatCandidateReason): Int = when (reason) {
    DebloatCandidateReason.GOOGLE_EXCLUDED -> R.string.debloat_reason_google_excluded
    DebloatCandidateReason.RECENTLY_USED -> R.string.debloat_reason_recently_used
    DebloatCandidateReason.REQUIRED_BY_INSTALLED_APP -> R.string.debloat_reason_dependency
    DebloatCandidateReason.ADVANCED_CLASS -> R.string.debloat_reason_advanced
    DebloatCandidateReason.EXPERT_CLASS -> R.string.debloat_reason_expert
    DebloatCandidateReason.MANUAL_SELECTION -> R.string.debloat_reason_manual_selection
    DebloatCandidateReason.DISABLE_ONLY -> R.string.debloat_reason_disable_only
}
